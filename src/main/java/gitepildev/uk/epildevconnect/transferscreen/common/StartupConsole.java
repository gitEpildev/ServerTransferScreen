package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Native console banners in the TeleHop style.
public final class StartupConsole {
    private static final TextColor GREEN = TextColor.color(0x22c55e);
    private static final TextColor ORANGE = TextColor.color(0xf59e0b);
    private static final TextColor RED = TextColor.color(0xef4444);
    private static final TextColor PURPLE = TextColor.color(0xa855f7);
    private static final List<TextColor> ROW_COLOURS = List.of(GREEN, ORANGE, RED, PURPLE, PURPLE, GREEN);
    private static final Map<Character, List<String>> LETTERS = Map.of(
            'B', List.of("██████╗ ", "██╔══██╗", "██████╔╝", "██╔══██╗", "██████╔╝", "╚═════╝ "),
            'V', List.of("██╗   ██╗", "██║   ██║", "██║   ██║", "╚██╗ ██╔╝", " ╚████╔╝ ", "  ╚═══╝  "),
            'S', List.of("███████╗", "██╔════╝", "███████╗", "╚════██║", "███████║", "╚══════╝"),
            'T', List.of("████████╗", "╚══██╔══╝", "   ██║   ", "   ██║   ", "   ██║   ", "   ╚═╝   "));

    private StartupConsole() {}

    public static List<Component> banner(String abbreviation, String version, String platform, String runtime) {
        if (!abbreviation.equals("BSTS") && !abbreviation.equals("VSTS")) throw new IllegalArgumentException("Unknown platform banner");
        List<Component> lines = new ArrayList<>();
        lines.add(Component.empty());
        for (int row = 0; row < 6; row++) {
            StringBuilder art = new StringBuilder("  ");
            for (char letter : abbreviation.toCharArray()) art.append(LETTERS.get(letter).get(row)).append(' ');
            lines.add(abbreviation.equals("BSTS")
                    ? MiniMessage.miniMessage().deserialize("<gradient:#22c55e:#f59e0b:#ef4444:#a855f7>" + art + "</gradient>")
                    : Component.text(art.toString(), ROW_COLOURS.get(row)));
        }
        lines.add(Component.empty());
        Component metadata = Component.text("  ")
                .append(label("Version: ", version)).append(separator()).append(label("Platform: ", platform));
        if (abbreviation.equals("BSTS")) {
            lines.add(metadata.append(separator()).append(label("MC: ", runtime.split("-", 2)[0])));
            lines.add(Component.text("  ").append(label("Author: ", "GitEpildev"))
                    .append(separator()).append(label("Website: ", "developer.epildevconnect.uk")));
        } else {
            lines.add(metadata.append(separator()).append(label("Author: ", "GitEpildev")));
        }
        lines.add(Component.empty());
        return List.copyOf(lines);
    }

    private static Component label(String label, String value) {
        return Component.text(label, GREEN).append(Component.text(value, NamedTextColor.WHITE));
    }

    private static Component separator() {
        return Component.text("  |  ", NamedTextColor.GRAY);
    }

    public static Component stage(String abbreviation, String message) {
        return Component.text("[" + abbreviation + "] ", ORANGE).append(Component.text(message, NamedTextColor.GRAY));
    }

    public static Component complete(String abbreviation, String detail) {
        return Component.text("[" + abbreviation + "] Startup complete! ", GREEN)
                .append(Component.text(detail, NamedTextColor.GRAY));
    }

    public static Component failed(String abbreviation) {
        return Component.text("[" + abbreviation + "] Startup failed. Check the configuration error in the console.", NamedTextColor.RED);
    }
}
