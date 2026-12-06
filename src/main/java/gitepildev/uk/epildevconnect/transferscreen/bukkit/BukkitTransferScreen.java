package gitepildev.uk.epildevconnect.transferscreen.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import gitepildev.uk.epildevconnect.transferscreen.common.*;

import java.util.*;
import java.util.logging.Level;

public final class BukkitTransferScreen extends JavaPlugin implements Listener, PluginMessageListener, CommandExecutor {
    private final Map<UUID, ArrivalGate> sessions = new HashMap<>();
    private final Map<UUID, WorldPresentationGate> worldGates = new HashMap<>();
    private Configuration config;

    @Override
    public void onEnable() {
        var console = getServer().getConsoleSender();
        StartupConsole.banner("BSTS", getDescription().getVersion(), getServer().getName(), getServer().getBukkitVersion())
                .forEach(line -> BackendText.send(console, line));
        BackendText.send(console, StartupConsole.stage("BSTS", "Loading and validating configuration..."));
        if (!reloadSettings()) {
            BackendText.send(console, StartupConsole.failed("BSTS"));
            getServer().getPluginManager().disablePlugin(this); return;
        }
        BackendText.send(console, StartupConsole.stage("BSTS", "Registering backend messaging and world-change listeners..."));
        getServer().getMessenger().registerIncomingPluginChannel(this, Bridge.CHANNEL, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, Bridge.CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
        BackendText.send(console, StartupConsole.stage("BSTS", "Registering administrator commands and active player sessions..."));
        Objects.requireNonNull(getCommand("bservertransferscreen")).setExecutor(this);
        getServer().getOnlinePlayers().forEach(this::beginSession);
        getLogger().info("ServerTransferScreen 1.0.0 enabled in " + (config.standalone() ? "standalone" : "proxy") + " mode");
        BackendText.send(console, StartupConsole.complete("BSTS", "Mode: " + (config.standalone() ? "standalone" : "proxy")
                + " | Presentation: " + config.enabled() + " | World changes: " + config.worldChanges()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        beginSession(player);
        ArrivalGate gate = sessions.get(player.getUniqueId());
        if (config.standalone() && config.initialJoin()) {
            getServer().getScheduler().runTask(this, () -> {
                if (current(player, gate) && config.standalone()) show(player, Phase.ARRIVED, "unknown", player.getWorld().getName());
            });
        }
    }

    private void beginSession(Player player) {
        ArrivalGate gate = new ArrivalGate();
        sessions.put(player.getUniqueId(), gate);
        worldGates.put(player.getUniqueId(), new WorldPresentationGate(System.nanoTime(), config.worldJoinGraceMs()));
        // Retry the same session token to cover proxy event ordering.
        for (long delay : new long[]{1, 5}) {
            getServer().getScheduler().runTaskLater(this, () -> {
                if (!current(player, gate) || !config.enabled() || config.standalone() || !config.bridge()) return;
                try { player.sendPluginMessage(this, Bridge.CHANNEL, Bridge.encode(new Bridge.Hello(gate.session()))); }
                catch (java.io.IOException ex) { getLogger().log(Level.WARNING, "Unable to announce arrival renderer", ex); }
            }, delay);
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] payload) {
        if (!channel.equals(Bridge.CHANNEL) || !config.enabled() || config.standalone() || !config.bridge()) return;
        // Plugin messages must run on the server thread.
        if (!Bukkit.isPrimaryThread()) return;
        ArrivalGate gate = sessions.get(player.getUniqueId());
        if (gate == null || !current(player, gate)) return;
        try {
            if (Bridge.decode(payload) instanceof Bridge.Arrival arrival && gate.accept(arrival)) {
                worldGates.get(player.getUniqueId()).suppress(System.nanoTime(), config.worldJoinGraceMs());
                BackendText.show(player, arrival.display());
            }
        } catch (java.io.IOException ignored) {
            // Drop malformed bridge data.
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void worldSending(PlayerTeleportEvent event) {
        if (!worldPresentationReady(event.getPlayer()) || event.getTo() == null || event.getTo().getWorld() == null
                || event.getFrom().getWorld() == event.getTo().getWorld()) return;
        show(event.getPlayer(), Phase.SENDING, event.getFrom().getWorld().getName(), event.getTo().getWorld().getName());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void portalSending(PlayerPortalEvent event) { worldSending(event); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void worldArrived(PlayerChangedWorldEvent event) {
        if (!worldPresentationReady(event.getPlayer())) return;
        Player player = event.getPlayer();
        show(player, Phase.ARRIVED, event.getFrom().getName(), player.getWorld().getName());
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
        worldGates.remove(event.getPlayer().getUniqueId());
    }

    private boolean worldPresentationReady(Player player) {
        WorldPresentationGate gate = worldGates.get(player.getUniqueId());
        return config.enabled() && config.worldChanges() && gate != null && gate.ready(System.nanoTime());
    }

    private boolean current(Player player, ArrivalGate gate) {
        return player.isOnline() && Bukkit.getPlayer(player.getUniqueId()) == player && sessions.get(player.getUniqueId()) == gate;
    }
    private void show(Player player, Phase phase, String from, String to) {
        config.display(phase, new TransferContext(player.getName(), from, to, "")).ifPresent(d -> BackendText.show(player, d));
    }

    private boolean reloadSettings() {
        try { config = Configuration.loadCompatible(getDataFolder().toPath(), getDataFolder().toPath().resolveSibling("TransferScreen")); return true; }
        catch (Exception ex) { getLogger().log(Level.SEVERE, "Configuration rejected; active settings retained", ex); return false; }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String message;
        if (!sender.hasPermission("transferscreen.admin")) message = "denied";
        else if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            message = reloadSettings() ? "reloaded" : "reload-failed";
        } else if (args.length == 4 && args[0].equalsIgnoreCase("preview")) {
            if (!(sender instanceof Player player)) message = "player-only";
            else {
                try {
                    show(player, Phase.valueOf(args[1].toUpperCase(Locale.ROOT)), args[2], args[3]);
                    return true;
                } catch (IllegalArgumentException ex) { message = "invalid-preview"; }
            }
        } else message = "help";
        BackendText.send(sender, config.adminMessage(message, "bservertransferscreen"));
        return true;
    }

    @Override
    public void onDisable() {
        getServer().getScheduler().cancelTasks(this);
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
        sessions.clear();
        worldGates.clear();
    }
}
