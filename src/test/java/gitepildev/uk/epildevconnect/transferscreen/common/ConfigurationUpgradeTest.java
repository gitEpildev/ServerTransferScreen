package gitepildev.uk.epildevconnect.transferscreen.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// Verify upgrades preserve customised files.
class ConfigurationUpgradeTest {
    @TempDir Path directory;

    @Test void proxyConfigurationKeepsCustomBrandRoutesAndTimings() throws Exception {
        verifyExistingProfile("proxy");
    }

    @Test void standaloneConfigurationKeepsCustomBrandRoutesAndTimings() throws Exception {
        verifyExistingProfile("standalone");
    }

    private void verifyExistingProfile(String mode) throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings)
                .replace("bukkit-mode: proxy", "bukkit-mode: " + mode)
                .replace("before-transfer-ms: 300", "before-transfer-ms: 725")
                .replaceAll("(?m)^world-join-grace-ms:.*\\R?", "") + "# Retain this operator comment.\n");
        Path messages = directory.resolve("messages.yml");
        Files.writeString(messages, Files.readString(messages).replace("<brand>", "<aqua>Custom network</aqua>"));
        Map<Path, byte[]> before = new LinkedHashMap<>();
        for (String name : new String[]{"config.yml", "messages.yml", "servers.yml"}) {
            Path file = directory.resolve(name);
            before.put(file, Files.readAllBytes(file));
        }
        Configuration loaded = Configuration.load(directory);
        assertEquals(mode.equals("standalone"), loaded.standalone());
        assertEquals(725, loaded.beforeTransferMs());
        assertEquals(1500, loaded.worldJoinGraceMs());
        for (var entry : before.entrySet()) assertArrayEquals(entry.getValue(), Files.readAllBytes(entry.getKey()));
    }

    @Test void missingDefaultIsCreatedWithoutOverwritingExistingFiles() throws Exception {
        Configuration.load(directory);
        byte[] settings = Files.readAllBytes(directory.resolve("config.yml"));
        Files.delete(directory.resolve("servers.yml"));
        Configuration.load(directory);
        assertTrue(Files.isRegularFile(directory.resolve("servers.yml")));
        assertArrayEquals(settings, Files.readAllBytes(directory.resolve("config.yml")));
    }

    @Test void invalidExistingFileIsRetainedForOperatorRecovery() throws Exception {
        Configuration.load(directory);
        Path settings = directory.resolve("config.yml");
        byte[] invalid = "schema-version: 99\nenabled: false\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(settings, invalid);
        assertThrows(Exception.class, () -> Configuration.load(directory));
        assertArrayEquals(invalid, Files.readAllBytes(settings));
    }

    @Test void existingInstallationIsReusedWithoutCopyingOrChangingSettings() throws Exception {
        Path legacy = directory.resolve("TransferScreen");
        Path preferred = directory.resolve("ServerTransferScreen");
        Configuration.load(legacy);
        Path settings = legacy.resolve("config.yml");
        Files.writeString(settings, Files.readString(settings).replace("before-transfer-ms: 300", "before-transfer-ms: 725"));
        byte[] before = Files.readAllBytes(settings);
        assertEquals(725, Configuration.loadCompatible(preferred, legacy).beforeTransferMs());
        assertEquals(725, Configuration.loadCompatible(preferred, legacy).beforeTransferMs());
        assertArrayEquals(before, Files.readAllBytes(settings));
        assertFalse(Files.exists(preferred));
    }

    @Test void freshInstallationUsesTheNewFolderAndExistingNewSettingsTakePriority() throws Exception {
        Path legacy = directory.resolve("transfer-screen");
        Path preferred = directory.resolve("servertransferscreen");
        assertEquals(300, Configuration.loadCompatible(preferred, legacy).beforeTransferMs());
        assertTrue(Files.isRegularFile(preferred.resolve("config.yml")));
        Configuration.load(legacy);
        Files.writeString(legacy.resolve("config.yml"), "invalid legacy configuration");
        assertEquals(300, Configuration.loadCompatible(preferred, legacy).beforeTransferMs());
    }

    @Test void invalidLegacySettingsAreNotSilentlyReplacedWithDefaults() throws Exception {
        Path legacy = directory.resolve("transfer-screen");
        Path preferred = directory.resolve("servertransferscreen");
        Files.createDirectories(legacy);
        Files.createDirectories(preferred);
        byte[] invalid = "schema-version: 99\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(legacy.resolve("config.yml"), invalid);
        assertThrows(Exception.class, () -> Configuration.loadCompatible(preferred, legacy));
        assertArrayEquals(invalid, Files.readAllBytes(legacy.resolve("config.yml")));
        assertFalse(Files.exists(preferred.resolve("config.yml")));
    }
}
