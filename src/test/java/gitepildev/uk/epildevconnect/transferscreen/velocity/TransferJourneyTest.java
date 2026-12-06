package gitepildev.uk.epildevconnect.transferscreen.velocity;

import com.velocitypowered.api.command.*;
import com.velocitypowered.api.event.*;
import com.velocitypowered.api.event.connection.*;
import com.velocitypowered.api.event.player.*;
import com.velocitypowered.api.event.proxy.*;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.proxy.messages.*;
import com.velocitypowered.api.proxy.server.*;
import com.velocitypowered.api.scheduler.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import gitepildev.uk.epildevconnect.transferscreen.common.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransferJourneyTest {
    @TempDir Path directory;
    ProxyServer proxy;
    Player player;
    VelocityTransferScreen plugin;
    AtomicReference<ServerConnection> current;
    Node eu, lobby, usa;
    List<Job> jobs;

    record Node(RegisteredServer server, ServerConnection connection) {}
    static final class Job {
        final Runnable run;
        final ScheduledTask task = mock(ScheduledTask.class);
        long delay;
        boolean cancelled;
        Job(Runnable run) { this.run = run; doAnswer(i -> { cancelled = true; return null; }).when(task).cancel(); }
        void fire() { if (!cancelled) run.run(); }
    }

    @BeforeEach void setUp() {
        jobs = new ArrayList<>();
        proxy = mock(ProxyServer.class);
        when(proxy.getConsoleCommandSource()).thenReturn(mock(ConsoleCommandSource.class));
        var version = new com.velocitypowered.api.util.ProxyVersion("Velocity", "Velocity team", "4.3.1");
        when(proxy.getVersion()).thenReturn(version);
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getUsername()).thenReturn("Epildev");
        when(player.isActive()).thenReturn(true);
        current = new AtomicReference<>();
        when(player.getCurrentServer()).thenAnswer(i -> Optional.ofNullable(current.get()));
        eu = node("eu"); lobby = node("lobby-eu"); usa = node("usa"); current.set(eu.connection());
        var scheduler = mock(Scheduler.class);
        when(proxy.getScheduler()).thenReturn(scheduler);
        when(scheduler.buildTask(any(), any(Runnable.class))).thenAnswer(i -> {
            var job = new Job(i.getArgument(1));
            var builder = mock(Scheduler.TaskBuilder.class);
            when(builder.delay(anyLong(), any(TimeUnit.class))).thenAnswer(delay -> {
                job.delay = delay.getArgument(0); return builder;
            });
            when(builder.schedule()).thenAnswer(schedule -> { jobs.add(job); return job.task; });
            return builder;
        });
        when(scheduler.tasksByPlugin(any())).thenAnswer(i -> jobs.stream().map(j -> j.task).toList());
        when(proxy.getChannelRegistrar()).thenReturn(mock(ChannelRegistrar.class));
        var commands = mock(CommandManager.class);
        var meta = mock(CommandMeta.Builder.class, RETURNS_SELF);
        when(meta.build()).thenReturn(mock(CommandMeta.class));
        when(commands.metaBuilder(anyString())).thenReturn(meta);
        when(proxy.getCommandManager()).thenReturn(commands);
        plugin = new VelocityTransferScreen(proxy, mock(Logger.class), directory);
        plugin.initialise(new ProxyInitializeEvent());
    }

    Node node(String name) {
        var server = mock(RegisteredServer.class);
        var connection = mock(ServerConnection.class);
        var info = new ServerInfo(name, new InetSocketAddress("127.0.0.1", 25565));
        when(server.getServerInfo()).thenReturn(info);
        when(connection.getServerInfo()).thenReturn(info);
        when(connection.getServer()).thenReturn(server);
        when(connection.getPlayer()).thenReturn(player);
        when(connection.sendPluginMessage(any(), any(byte[].class))).thenReturn(true);
        return new Node(server, connection);
    }
    EventTask begin(Node target) { return plugin.sending(new ServerPreConnectEvent(player, target.server(), current.get().getServer())); }
    void connect(Node target, Node previous) {
        current.set(target.connection());
        plugin.arrived(new ServerPostConnectEvent(player, previous.server()));
    }
    void runJobs(long delay) { List.copyOf(jobs).stream().filter(j -> j.delay == delay).forEach(Job::fire); }
    void hello(Node source, UUID token) throws Exception {
        plugin.bridge(new PluginMessageEvent(source.connection(), player, MinecraftChannelIdentifier.from(Bridge.CHANNEL), Bridge.encode(new Bridge.Hello(token))));
    }

    @Test void sendsBeforeConnectionAndConfirmsActualArrival() throws Exception {
        assertNotNull(begin(lobby));
        verify(player, times(1)).showTitle(any(Title.class));
        assertSame(eu.connection(), current.get());
        connect(lobby, eu);
        verify(player, times(1)).showTitle(any(Title.class));
        runJobs(750);
        verify(player, times(2)).showTitle(any(Title.class));
        runJobs(15000);
        verify(player, times(2)).showTitle(any(Title.class));
    }
    @Test void companionWinsWithoutDuplicateProxyArrival() throws Exception {
        begin(lobby); connect(lobby, eu);
        UUID token = UUID.randomUUID();
        hello(lobby, token); hello(lobby, token);
        runJobs(750);
        verify(lobby.connection(), times(1)).sendPluginMessage(any(), any(byte[].class));
        verify(player, times(1)).showTitle(any(Title.class));
    }
    @Test void companionReadyBeforePostConnectStillWorks() throws Exception {
        begin(lobby); current.set(lobby.connection());
        hello(lobby, UUID.randomUUID());
        plugin.arrived(new ServerPostConnectEvent(player, eu.server()));
        runJobs(750);
        verify(lobby.connection(), times(1)).sendPluginMessage(any(), any(byte[].class));
        verify(player, times(1)).showTitle(any(Title.class));
    }
    @Test void lateCompanionCannotRepeatProxyArrival() throws Exception {
        begin(lobby); connect(lobby, eu); runJobs(750);
        hello(lobby, UUID.randomUUID());
        verify(lobby.connection(), never()).sendPluginMessage(any(), any(byte[].class));
        verify(player, times(2)).showTitle(any(Title.class));
    }
    @Test void failedBridgeFallsBackToProxy() throws Exception {
        when(lobby.connection().sendPluginMessage(any(), any(byte[].class))).thenReturn(false);
        begin(lobby); connect(lobby, eu); hello(lobby, UUID.randomUUID()); runJobs(750);
        verify(player, times(2)).showTitle(any(Title.class));
    }
    @Test void timeoutIsFiniteAndCannotLaterFireAfterArrival() {
        begin(lobby); runJobs(15000);
        verify(player, times(2)).showTitle(any(Title.class));
        connect(lobby, eu); runJobs(750);
        verify(player, times(3)).showTitle(any(Title.class));
    }
    @Test void fastSecondTransferCancelsStaleArrivalAndTimeout() {
        begin(lobby); connect(lobby, eu);
        begin(usa); connect(usa, lobby);
        runJobs(750); runJobs(15000);
        verify(player, times(3)).showTitle(any(Title.class));
    }
    @Test void disconnectRemovesDelayedWork() {
        begin(lobby); connect(lobby, eu);
        plugin.disconnected(new DisconnectEvent(player, DisconnectEvent.LoginStatus.SUCCESSFUL_LOGIN));
        runJobs(750); runJobs(15000);
        verify(player, times(1)).showTitle(any(Title.class));
    }
    @Test void deniedTransferDoesNotShowSending() {
        var event = new ServerPreConnectEvent(player, lobby.server(), eu.server());
        event.setResult(ServerPreConnectEvent.ServerResult.denied());
        assertNull(plugin.sending(event));
        verify(player, never()).showTitle(any());
    }
    @Test void firstJoinAndSameServerAreSilentByDefault() {
        assertNull(plugin.sending(new ServerPreConnectEvent(player, lobby.server(), null)));
        assertNull(begin(eu));
        verify(player, never()).showTitle(any());
    }
    @Test void failureRetainsBanMessageAndProxyResult() {
        begin(lobby);
        var result = KickedFromServerEvent.DisconnectPlayer.create(Component.text("Your configured ban message"));
        var event = new KickedFromServerEvent(player, lobby.server(), Component.text("Denied"), true, result);
        plugin.failed(event);
        assertSame(result, event.getResult());
        runJobs(15000);
        verify(player, times(2)).showTitle(any());
    }
    @Test void consumesClientChannelAndRejectsPreviousServer() throws Exception {
        begin(lobby); connect(lobby, eu);
        byte[] data = Bridge.encode(new Bridge.Hello(UUID.randomUUID()));
        var forged = new PluginMessageEvent(player, lobby.connection(), MinecraftChannelIdentifier.from(Bridge.CHANNEL), data);
        plugin.bridge(forged);
        assertFalse(forged.getResult().isAllowed());
        hello(eu, UUID.randomUUID());
        verify(eu.connection(), never()).sendPluginMessage(any(), any(byte[].class));
        verify(lobby.connection(), never()).sendPluginMessage(any(), any(byte[].class));
    }
    @Test void unrelatedChannelRemainsUntouchedAndBadSchemaIsConsumed() {
        var unrelated = new PluginMessageEvent(player, lobby.connection(), MinecraftChannelIdentifier.from("example:test"), new byte[0]);
        plugin.bridge(unrelated);
        assertTrue(unrelated.getResult().isAllowed());
        var bad = new PluginMessageEvent(eu.connection(), player, MinecraftChannelIdentifier.from(Bridge.CHANNEL), new byte[]{99,0});
        plugin.bridge(bad);
        assertFalse(bad.getResult().isAllowed());
    }
    @Test void shutdownResumesPendingEventExactlyOnce() {
        EventTask task = begin(lobby);
        var continuation = mock(Continuation.class);
        task.execute(continuation);
        plugin.shutdown(new ProxyShutdownEvent());
        runJobs(300);
        verify(continuation, times(1)).resume();
    }
    @Test void malformedReloadKeepsWorkingSettings() throws Exception {
        Files.writeString(directory.resolve("messages.yml"), "bad: [");
        var invocation = mock(SimpleCommand.Invocation.class);
        when(invocation.source()).thenReturn(player);
        when(player.hasPermission("transferscreen.admin")).thenReturn(true);
        when(invocation.arguments()).thenReturn(new String[]{"reload"});
        plugin.execute(invocation);
        assertNotNull(begin(lobby));
        verify(player, times(1)).showTitle(any());
    }

    @Test void disablingPresentationDuringTransferStillConfirmsItsArrival() throws Exception {
        begin(lobby);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replace("enabled: true", "enabled: false"));
        var invocation = mock(SimpleCommand.Invocation.class);
        when(invocation.source()).thenReturn(player);
        when(player.hasPermission("transferscreen.admin")).thenReturn(true);
        when(invocation.arguments()).thenReturn(new String[]{"reload"});
        plugin.execute(invocation);
        connect(lobby, eu);
        runJobs(750);
        verify(player, times(2)).showTitle(any());
        runJobs(15000);
        assertNull(begin(eu));
        verify(player, times(2)).showTitle(any());
    }

    @Test void ordinaryPlayerCannotReloadPreviewOrDiscoverAdminCommand() {
        var invocation = mock(SimpleCommand.Invocation.class);
        when(invocation.source()).thenReturn(player);
        when(invocation.arguments()).thenReturn(new String[]{"preview", "arrived", "eu", "lobby-eu"});
        assertFalse(plugin.hasPermission(invocation));
        plugin.execute(invocation);
        verify(player, never()).showTitle(any());
        when(invocation.arguments()).thenReturn(new String[]{"reload"});
        plugin.execute(invocation);
        verify(player, times(2)).sendMessage(any(Component.class));
    }

    @Test void explicitAdminPermissionAllowsManagement() {
        var invocation = mock(SimpleCommand.Invocation.class);
        when(invocation.source()).thenReturn(player);
        when(player.hasPermission("transferscreen.admin")).thenReturn(true);
        assertTrue(plugin.hasPermission(invocation));
    }

    @Test void invalidStartupReportsFailureWithoutClaimingReadiness() throws Exception {
        Files.writeString(directory.resolve("config.yml"), "schema-version: 99\n");
        var console = proxy.getConsoleCommandSource();
        clearInvocations(console, proxy.getChannelRegistrar());
        var rejected = new VelocityTransferScreen(proxy, mock(Logger.class), directory);
        rejected.initialise(new ProxyInitializeEvent());
        var lines = org.mockito.ArgumentCaptor.forClass(Component.class);
        verify(console, atLeastOnce()).sendMessage(lines.capture());
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        var text = lines.getAllValues().stream().map(plain::serialize).toList();
        assertTrue(text.stream().anyMatch(line -> line.contains("[VSTS] Startup failed")));
        assertFalse(text.stream().anyMatch(line -> line.contains("Startup complete")));
        verifyNoInteractions(proxy.getChannelRegistrar());
    }
}
