package gitepildev.uk.epildevconnect.transferscreen.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.event.*;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.*;
import com.velocitypowered.api.event.proxy.*;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.slf4j.Logger;
import gitepildev.uk.epildevconnect.transferscreen.common.*;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Plugin(id = "servertransferscreen", name = "ServerTransferScreen", version = "1.0.0",
        description = "Configurable sending, arrival and failure presentation", authors = {"GitEpildev"})
public final class VelocityTransferScreen implements SimpleCommand {
    private static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(Bridge.CHANNEL);
    private final ProxyServer proxy;
    private final Logger logger;
    private final Path directory;
    private final Map<UUID, State> players = new ConcurrentHashMap<>();
    private final Set<Resume> continuations = ConcurrentHashMap.newKeySet();
    private volatile Configuration config;
    private volatile boolean stopping;

    @Inject
    public VelocityTransferScreen(ProxyServer proxy, Logger logger, @DataDirectory Path directory) {
        this.proxy = proxy; this.logger = logger; this.directory = directory;
    }

    @Subscribe
    public void initialise(ProxyInitializeEvent event) {
        var console = proxy.getConsoleCommandSource();
        String version = VelocityTransferScreen.class.getAnnotation(Plugin.class).version();
        StartupConsole.banner("VSTS", version, "Velocity", proxy.getVersion().getVersion()).forEach(console::sendMessage);
        console.sendMessage(StartupConsole.stage("VSTS", "Loading and validating configuration..."));
        if (!reload()) {
            console.sendMessage(StartupConsole.failed("VSTS"));
            return;
        }
        console.sendMessage(StartupConsole.stage("VSTS", "Registering backend messaging channel..."));
        proxy.getChannelRegistrar().register(CHANNEL);
        console.sendMessage(StartupConsole.stage("VSTS", "Registering administrator commands and aliases..."));
        proxy.getCommandManager().register(proxy.getCommandManager().metaBuilder("servertransferscreen")
                .aliases("transferscreen", "vtransferscreen", "tscreen", "vservertransferscreen", "stscreen").plugin(this).build(), this);
        logger.info("ServerTransferScreen 1.0.0 initialised; presentation enabled: {}", config != null && config.enabled());
        console.sendMessage(StartupConsole.complete("VSTS", "Presentation: " + config.enabled()
                + " | Backend bridge: " + config.bridge() + " | Routing: existing Velocity network"));
    }

    // Observe the allowed destination without changing routing.
    @Subscribe(order = PostOrder.LAST)
    public EventTask sending(ServerPreConnectEvent event) {
        Configuration current = config;
        if (current == null || stopping || !current.enabled() || !event.getResult().isAllowed()) return null;
        var destination = event.getResult().getServer().orElse(null);
        if (destination == null) return null;
        Player player = event.getPlayer();
        String from = event.getPreviousServer() == null ? "unknown" : event.getPreviousServer().getServerInfo().getName();
        String to = destination.getServerInfo().getName();
        if (from.equals(to) || (event.getPreviousServer() == null && !current.initialJoin())) return null;
        TransferContext context = new TransferContext(player.getUsername(), from, to, "");
        var display = current.display(Phase.SENDING, context);
        State state = state(player);
        synchronized (state) {
            state.cancelAttempt();
            if (display.isEmpty()) return null;
            Attempt attempt = new Attempt(context, current);
            state.attempt = attempt;
            display.get().show(player);
            attempt.expiry = later(current.timeoutMs(), () -> timeout(state, attempt));
        }
        // Initial login may still be in the configuration protocol.
        if (current.beforeTransferMs() == 0 || event.getPreviousServer() == null) return null;
        return EventTask.withContinuation(continuation -> {
            Resume resume = new Resume(continuation);
            continuations.add(resume);
            if (stopping) resume.run();
            else {
                try { later(current.beforeTransferMs(), resume); }
                catch (RuntimeException ex) { resume.run(); }
            }
        });
    }

    @Subscribe(order = PostOrder.LAST)
    public void arrived(ServerPostConnectEvent event) {
        Configuration current = config;
        if (current == null || stopping) return;
        Player player = event.getPlayer();
        var connection = player.getCurrentServer().orElse(null);
        if (connection == null) return;
        State state = state(player);
        synchronized (state) {
            // Finish the journey with the settings it started with.
            Configuration journey = state.attempt == null ? current : state.attempt.config;
            if (!journey.enabled()) return;
            String to = connection.getServerInfo().getName();
            String from = event.getPreviousServer() == null ? "unknown" : event.getPreviousServer().getServerInfo().getName();
            if (event.getPreviousServer() == null && !journey.initialJoin()) { state.cancelAttempt(); return; }
            if (from.equals(to)) { state.cancelAttempt(); return; }
            Attempt attempt = state.attempt;
            if (attempt == null || !attempt.context.to().equals(to)) {
                state.cancelAttempt();
                attempt = new Attempt(new TransferContext(player.getUsername(), from, to, ""), journey);
                state.attempt = attempt;
            }
            if (attempt.arrived) return;
            attempt.arrived = true;
            attempt.connection = connection;
            if (attempt.expiry != null) attempt.expiry.cancel();
            if (tryBridge(state, attempt)) return;
            Attempt confirmed = attempt;
            attempt.fallback = later(attempt.config.arrivalFallbackMs(), () -> {
                synchronized (state) {
                    if (!isCurrent(state, confirmed) || !onConnection(state.player, confirmed.connection)) return;
                    show(state.player, confirmed, Phase.ARRIVED);
                    state.cancelAttempt();
                }
            });
        }
    }

    @Subscribe(order = PostOrder.LAST)
    public void failed(KickedFromServerEvent event) {
        if (!event.kickedDuringServerConnect()) return;
        State state = players.get(event.getPlayer().getUniqueId());
        if (state == null || state.player != event.getPlayer()) return;
        synchronized (state) {
            Attempt attempt = state.attempt;
            if (attempt == null || attempt.arrived || !attempt.context.to().equals(event.getServer().getServerInfo().getName())) return;
            String reason = event.getServerKickReason().map(PlainTextComponentSerializer.plainText()::serialize).orElse("");
            var failure = new TransferContext(attempt.context.player(), attempt.context.from(), attempt.context.to(), reason);
            if (state.player.isActive()) attempt.config.display(Phase.FAILED, failure).ifPresent(d -> d.show(state.player));
            state.cancelAttempt();
        }
        // Preserve the original kick result and ban message.
    }

    @Subscribe
    public void bridge(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(CHANNEL)) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        if (!(event.getSource() instanceof ServerConnection connection)
                || !(event.getTarget() instanceof Player player)
                || connection.getPlayer() != player || !onConnection(player, connection)
                || config == null || !config.bridge() || stopping) return;
        try {
            if (!(Bridge.decode(event.getData()) instanceof Bridge.Hello hello)) return;
            State state = state(player);
            synchronized (state) {
                state.hello = hello;
                state.helloConnection = connection;
                if (state.attempt != null && state.attempt.arrived) tryBridge(state, state.attempt);
            }
        } catch (java.io.IOException ignored) {
            // Drop malformed messages without forwarding or log spam.
        }
    }

    private boolean tryBridge(State state, Attempt attempt) {
        if (!attempt.config.bridge() || state.hello == null || state.helloConnection != attempt.connection
                || !isCurrent(state, attempt) || !onConnection(state.player, attempt.connection)) return false;
        var display = attempt.config.display(Phase.ARRIVED, attempt.context);
        if (display.isEmpty()) { state.cancelAttempt(); return true; }
        try {
            if (!attempt.connection.sendPluginMessage(CHANNEL, Bridge.encode(new Bridge.Arrival(
                    state.hello.session(), attempt.id, display.get())))) return false;
            state.cancelAttempt();
            return true;
        } catch (java.io.IOException ex) {
            logger.warn("Arrival presentation exceeded bridge limits; using the proxy renderer");
            return false;
        }
    }

    private void timeout(State state, Attempt attempt) {
        synchronized (state) {
            if (!isCurrent(state, attempt) || attempt.arrived) return;
            if (state.player.isActive()) show(state.player, attempt, Phase.TIMEOUT);
            state.cancelAttempt();
        }
    }
    private void show(Player player, Attempt attempt, Phase phase) {
        if (player.isActive()) attempt.config.display(phase, attempt.context).ifPresent(d -> d.show(player));
    }
    private boolean isCurrent(State state, Attempt attempt) {
        return !stopping && players.get(state.player.getUniqueId()) == state && state.attempt == attempt && state.player.isActive();
    }
    private static boolean onConnection(Player player, ServerConnection connection) {
        return player.getCurrentServer().orElse(null) == connection;
    }
    private State state(Player player) {
        return players.compute(player.getUniqueId(), (id, existing) -> {
            if (existing != null && existing.player == player) return existing;
            if (existing != null) synchronized (existing) { existing.cancelAttempt(); }
            return new State(player);
        });
    }
    private ScheduledTask later(int milliseconds, Runnable task) {
        return proxy.getScheduler().buildTask(this, task).delay(milliseconds, TimeUnit.MILLISECONDS).schedule();
    }

    @Subscribe
    public void disconnected(DisconnectEvent event) {
        State state = players.get(event.getPlayer().getUniqueId());
        if (state != null && state.player == event.getPlayer() && players.remove(event.getPlayer().getUniqueId(), state)) {
            synchronized (state) { state.cancelAttempt(); }
        }
    }
    @Subscribe
    public void shutdown(ProxyShutdownEvent event) {
        stopping = true;
        continuations.forEach(Resume::run);
        proxy.getScheduler().tasksByPlugin(this).forEach(ScheduledTask::cancel);
        players.clear();
        proxy.getChannelRegistrar().unregister(CHANNEL);
    }

    private synchronized boolean reload() {
        try { config = Configuration.loadCompatible(directory, directory.resolveSibling("transfer-screen")); return true; }
        catch (Exception ex) { logger.error("ServerTransferScreen configuration rejected; active settings retained", ex); return false; }
    }
    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("transferscreen.admin");
    }
    @Override
    public void execute(Invocation invocation) {
        Configuration current = config;
        if (current == null) {
            // Failed initial setup has no usable configured message.
            invocation.source().sendMessage(Component.text("ServerTransferScreen configuration is unavailable. Check the server log."));
            return;
        }
        if (!invocation.source().hasPermission("transferscreen.admin")) {
            invocation.source().sendMessage(current.adminMessage("denied", "servertransferscreen")); return;
        }
        String[] args = invocation.arguments();
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            boolean ok = reload();
            invocation.source().sendMessage((ok ? config : current).adminMessage(ok ? "reloaded" : "reload-failed", "servertransferscreen"));
        } else if (args.length == 4 && args[0].equalsIgnoreCase("preview")) {
            if (!(invocation.source() instanceof Player player)) {
                invocation.source().sendMessage(current.adminMessage("player-only", "servertransferscreen")); return;
            }
            try {
                current.display(Phase.valueOf(args[1].toUpperCase(Locale.ROOT)),
                        new TransferContext(player.getUsername(), args[2], args[3], "Preview"))
                        .ifPresent(d -> d.show(player));
            } catch (IllegalArgumentException ex) {
                player.sendMessage(current.adminMessage("invalid-preview", "servertransferscreen"));
            }
        } else invocation.source().sendMessage(current.adminMessage("help", "servertransferscreen"));
    }

    private static final class State {
        final Player player;
        Attempt attempt;
        Bridge.Hello hello;
        ServerConnection helloConnection;
        State(Player player) { this.player = player; }
        void cancelAttempt() {
            if (attempt == null) return;
            if (attempt.expiry != null) attempt.expiry.cancel();
            if (attempt.fallback != null) attempt.fallback.cancel();
            attempt = null;
        }
    }
    private static final class Attempt {
        final UUID id = UUID.randomUUID();
        final TransferContext context;
        final Configuration config;
        ScheduledTask expiry, fallback;
        boolean arrived;
        ServerConnection connection;
        Attempt(TransferContext context, Configuration config) { this.context = context; this.config = config; }
    }
    private final class Resume implements Runnable {
        private final Continuation continuation;
        private final AtomicBoolean resumed = new AtomicBoolean();
        Resume(Continuation continuation) { this.continuation = continuation; }
        @Override public void run() {
            if (resumed.compareAndSet(false, true)) {
                continuations.remove(this);
                continuation.resume();
            }
        }
    }
}
