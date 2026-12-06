package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LanguageTest {
    @TempDir Path directory;
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private Configuration language(String code) throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replaceAll("(?m)^language:.*$", "language: " + code));
        return Configuration.load(directory);
    }

    @Test void everyBundledLanguageRendersMessagesAndKeepsDestinationPlaceholders() throws Exception {
        var expected = Map.of("en", "Welcome to Lobby", "nl", "Welkom bij Lobby",
                "de", "Willkommen auf Lobby", "es", "Te damos la bienvenida a Lobby",
                "zh", "欢迎来到 Lobby", "pl", "Witaj na Lobby");
        for (var entry : expected.entrySet()) {
            var config = language(entry.getKey());
            assertEquals(entry.getValue(), PLAIN.serialize(config.display(Phase.ARRIVED,
                    new TransferContext("Player", "eu", "lobby", "")).orElseThrow().subtitle()));
            for (Phase phase : Phase.values()) {
                assertFalse(PLAIN.serialize(config.display(phase,
                        new TransferContext("Player", "eu", "lobby", "")).orElseThrow().subtitle()).isBlank());
            }
            assertTrue(PLAIN.serialize(config.adminMessage("help", "stscreen")).contains("/stscreen reload"));
            assertFalse(PLAIN.serialize(config.adminMessage("denied", "stscreen")).isBlank());
        }
    }

    @Test void legacyProfileWithoutLanguageKeepsCustomMessagesAndAllExistingBytes() throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replaceAll("(?m)^language:.*\\R", ""));
        Path messages = directory.resolve("messages.yml");
        Files.writeString(messages, Files.readString(messages).replace("Welcome to", "Custom arrival at"));
        byte[] before = Files.readAllBytes(messages);
        assertEquals("Custom arrival at Lobby", PLAIN.serialize(Configuration.load(directory).display(
                Phase.ARRIVED, new TransferContext("Player", "eu", "lobby", "")).orElseThrow().subtitle()));
        assertArrayEquals(before, Files.readAllBytes(messages));
        assertFalse(Files.readString(settings).contains("language: custom"));
    }

    @Test void partialTranslationUsesItsBundledLanguageAndPreservesExplicitEmptyText() throws Exception {
        language("nl");
        Path selected = directory.resolve("languages/nl.yml");
        String partial = "schema-version: 1\nphases:\n  arrived:\n    subtitle: ''\nadmin:\n  denied: '<red>Eigen tekst</red>'\n";
        Files.writeString(selected, partial);
        var config = Configuration.load(directory);
        assertEquals("Eigen tekst", PLAIN.serialize(config.adminMessage("denied", "stscreen")));
        assertEquals("De configuratie van ServerTransferScreen is opnieuw geladen.",
                PLAIN.serialize(config.adminMessage("reloaded", "stscreen")));
        assertEquals("", PLAIN.serialize(config.display(Phase.ARRIVED,
                new TransferContext("A", "eu", "lobby", "")).orElseThrow().subtitle()));
        assertEquals(partial, Files.readString(selected));
    }

    @Test void customLanguageFallsBackThroughEditableAndBundledEnglish() throws Exception {
        Configuration.load(directory);
        Files.writeString(directory.resolve("languages/fr.yml"), "schema-version: 1\nadmin:\n  denied: '<red>Accès refusé.</red>'\n");
        Files.writeString(directory.resolve("languages/en.yml"), "schema-version: 1\nadmin:\n  reloaded: '<green>Custom English reload</green>'\n");
        var config = language("fr");
        assertEquals("Accès refusé.", PLAIN.serialize(config.adminMessage("denied", "stscreen")));
        assertEquals("Custom English reload", PLAIN.serialize(config.adminMessage("reloaded", "stscreen")));
        assertEquals("Run previews as a player.", PLAIN.serialize(config.adminMessage("player-only", "stscreen")));
        assertEquals("Custom English reload", PLAIN.serialize(language("en").adminMessage("reloaded", "stscreen")));
    }

    @Test void invalidSelectedFilesFailWithoutResettingTheFile() throws Exception {
        language("de");
        Path selected = directory.resolve("languages/de.yml");
        String invalid = "schema-version: 1\nadmin:\n  denied: '<red>Unclosed'\n";
        Files.writeString(selected, invalid);
        assertThrows(Exception.class, () -> Configuration.load(directory));
        assertEquals(invalid, Files.readString(selected));
    }

    @Test void missingLanguageAndPathTraversalAreRejected() throws Exception {
        assertThrows(Exception.class, () -> language("fr"));
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replace("language: fr", "language: ../messages"));
        assertThrows(Exception.class, () -> Configuration.load(directory));
    }
}
