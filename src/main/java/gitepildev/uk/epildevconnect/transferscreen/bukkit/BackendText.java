package gitepildev.uk.epildevconnect.transferscreen.bukkit;

import gitepildev.uk.epildevconnect.transferscreen.common.Display;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.json.JSONOptions;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

// Use native Paper components or supported Bukkit APIs.
final class BackendText {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private BackendText() {}

    @SuppressWarnings("deprecation")
    static void show(Player player, Display display) {
        if (player instanceof Audience audience) { display.show(audience); return; }
        if (!display.title().equals(Component.empty()) || !display.subtitle().equals(Component.empty())) {
            player.sendTitle(LEGACY.serialize(display.title()), LEGACY.serialize(display.subtitle()),
                    ticks(display.fadeInMs()), ticks(display.stayMs()), ticks(display.fadeOutMs()));
        }
        if (!display.actionBar().equals(Component.empty())) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:title " + selector(player)
                    + " actionbar " + json(display.actionBar()));
        }
        if (!display.chat().equals(Component.empty())) send(player, display.chat());
    }

    static void send(CommandSender sender, Component component) {
        if (sender instanceof Audience audience) audience.sendMessage(component);
        else if (sender instanceof Player player) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:tellraw " + selector(player) + " " + json(component));
        } else sender.sendMessage(LEGACY.serialize(component));
    }

    private static int ticks(int milliseconds) { return (milliseconds + 49) / 50; }
    private static String selector(Player player) {
        return "@a[name=\"" + player.getName().replace("\\", "\\\\").replace("\"", "\\\"") + "\",limit=1]";
    }

    @SuppressWarnings("deprecation")
    private static String json(Component component) {
        // Bukkit needs JSON; Paper uses its native Adventure API.
        return GsonComponentSerializer.builder().options(JSONOptions.byDataVersion()
                .at(Bukkit.getUnsafe().getDataVersion())).build().serialize(component);
    }
}
