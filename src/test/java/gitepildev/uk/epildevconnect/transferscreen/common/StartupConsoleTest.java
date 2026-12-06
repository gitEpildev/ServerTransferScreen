package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StartupConsoleTest {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    @Test void bothPlatformsDisplayNativeColourAndRuntimeMetadata() {
        for (String name : new String[]{"BSTS", "VSTS"}) {
            var lines = StartupConsole.banner(name, "1.0.0", "Test platform", "test runtime");
            String text = String.join("\n", lines.stream().map(PLAIN::serialize).toList());
            assertTrue(text.contains("Version: 1.0.0  |  Platform: Test platform"));
            assertEquals(name.equals("BSTS") ? 11 : 10, lines.size());
            assertEquals(name.equals("BSTS"), text.contains("MC: test runtime"));
            assertTrue(text.contains("GitEpildev"));
            assertEquals(name.equals("BSTS"), text.contains("developer.epildevconnect.uk"));
            assertTrue(text.contains("████"));
            assertFalse(text.contains("<gradient"));
            assertFalse(text.contains("\u001b"));
            String colours = String.join("", lines.stream().map(GsonComponentSerializer.gson()::serialize).toList());
            for (int colour : new int[]{0x22c55e, 0xf59e0b, 0xef4444, 0xa855f7}) {
                assertTrue(hasColourNear(colours, colour), "Missing banner colour: " + Integer.toHexString(colour));
            }
        }
    }

    // Gradients sample colours between the configured stops.
    private static boolean hasColourNear(String json, int expected) {
        return java.util.regex.Pattern.compile("#[0-9A-Fa-f]{6}").matcher(json).results().anyMatch(match -> {
            int actual = Integer.parseInt(match.group().substring(1), 16);
            for (int shift : new int[]{0, 8, 16}) {
                if (Math.abs(((actual >> shift) & 255) - ((expected >> shift) & 255)) > 18) return false;
            }
            return true;
        });
    }

    @Test void statusMessagesAreDistinctAndDoNotInterpretRuntimeText() {
        assertEquals("[BSTS] Loading <literal>...", PLAIN.serialize(StartupConsole.stage("BSTS", "Loading <literal>...")));
        assertTrue(PLAIN.serialize(StartupConsole.complete("VSTS", "Presentation: false")).contains("Presentation: false"));
        assertFalse(PLAIN.serialize(StartupConsole.failed("VSTS")).contains("complete"));
        assertThrows(IllegalArgumentException.class, () -> StartupConsole.banner("OTHER", "1.0.0", "Paper", "1.21"));
    }
}
