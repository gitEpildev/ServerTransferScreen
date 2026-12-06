package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
    @TempDir Path directory;
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    @Test void sendingNamesActualDestinationAndKeepsRuntimeTextLiteral() throws Exception {
        var config = Configuration.load(directory);
        var display = config.display(Phase.SENDING, new TransferContext("Player", "eu", "lobby", "")).orElseThrow();
        assertEquals("Sending you to Lobby...", PLAIN.serialize(display.subtitle()));
        var injected = config.display(Phase.SENDING, new TransferContext("Player", "eu", "<red>fake</red>", "")).orElseThrow();
        assertEquals("Sending you to <red>fake</red>...", PLAIN.serialize(injected.subtitle()));
    }

    @Test void routeUsesFirstMatchAndInheritsOtherFields() throws Exception {
        Configuration.load(directory);
        Files.writeString(directory.resolve("servers.yml"), """
                schema-version: 1
                names: {eu: 'Survival EU', lobby-eu: 'Lobby EU'}
                routes:
                  - from: eu
                    to: lobby-eu
                    enabled: true
                    phases:
                      sending:
                        subtitle: '<gold>Sending to lobby</gold>'
                  - from: '*'
                    to: '*'
                    enabled: false
                    phases: {}
                """);
        var config = Configuration.load(directory);
        var selected = config.display(Phase.SENDING, new TransferContext("A", "eu", "lobby-eu", "")).orElseThrow();
        assertEquals("Sending to lobby", PLAIN.serialize(selected.subtitle()));
        assertEquals(15000, selected.stayMs());
        assertFalse(PLAIN.serialize(selected.title()).isBlank());
        assertTrue(config.display(Phase.SENDING, new TransferContext("A", "usa", "eu", "")).isEmpty());
    }

    @Test void existingConfigurationIsNeverOverwritten() throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        String changed = Files.readString(settings).replace("before-transfer-ms: 300", "before-transfer-ms: 650");
        Files.writeString(settings, changed);
        assertEquals(650, Configuration.load(directory).beforeTransferMs());
        assertEquals(changed, Files.readString(settings));
    }

    @Test void rejectsDuplicateKeys() throws Exception {
        Configuration.load(directory);
        Files.writeString(directory.resolve("config.yml"), "\nenabled: false\n", StandardOpenOption.APPEND);
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
    @Test void rejectsUnsafeYamlTags() throws Exception {
        Configuration.load(directory);
        Files.writeString(directory.resolve("servers.yml"), "!!java.lang.ProcessBuilder {}\n");
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
    @Test void rejectsOversizedConfiguration() throws Exception {
        Configuration.load(directory);
        Files.writeString(directory.resolve("messages.yml"), "#".repeat(262145));
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
    @Test void rejectsUnclosedFormattingEvenInInactiveRoutes() throws Exception {
        Configuration.load(directory);
        Path servers = directory.resolve("servers.yml");
        Files.writeString(servers, Files.readString(servers).replace("'Lobby'", "'<red>Lobby'"));
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
    @Test void rejectsOutOfRangeTimings() throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replace("before-transfer-ms: 300", "before-transfer-ms: -1"));
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
    @Test void disabledConfigurationEmitsNothing() throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replace("enabled: true", "enabled: false"));
        assertTrue(Configuration.load(directory).display(Phase.SENDING, new TransferContext("A", "eu", "lobby", "")).isEmpty());
    }
    @Test void operatorNamesMayUseMiniMessage() throws Exception {
        Configuration.load(directory);
        Path servers = directory.resolve("servers.yml");
        Files.writeString(servers, Files.readString(servers).replace("'Lobby'", "'<gold>Lobby</gold>'"));
        var display = Configuration.load(directory).display(Phase.ARRIVED, new TransferContext("A", "eu", "lobby", "")).orElseThrow();
        assertEquals("Welcome to Lobby", PLAIN.serialize(display.subtitle()));
    }
}
