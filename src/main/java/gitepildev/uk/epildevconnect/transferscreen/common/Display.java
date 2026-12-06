package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import java.time.Duration;

public record Display(Component title, Component subtitle, Component actionBar, Component chat,
                      int fadeInMs, int stayMs, int fadeOutMs) {
    public void show(Audience audience) {
        if (!title.equals(Component.empty()) || !subtitle.equals(Component.empty())) {
            audience.showTitle(Title.title(title, subtitle, Title.Times.times(
                    Duration.ofMillis(fadeInMs), Duration.ofMillis(stayMs), Duration.ofMillis(fadeOutMs))));
        }
        if (!actionBar.equals(Component.empty())) audience.sendActionBar(actionBar);
        if (!chat.equals(Component.empty())) audience.sendMessage(chat);
    }
}
