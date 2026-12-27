package dev.glacierlabs.glaciertabletop.runtime.util;

import dev.glacierlabs.glaciertabletop.runtime.platform.Names;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class Sounds {
    private Sounds() {
    }

    public static void play(Player player, String name) {
        play(player, name, 1F);
    }

    public static void play(Player player, String name, float pitch) {
        if (player == null || name == null || name.trim().isEmpty() || "NONE".equalsIgnoreCase(name.trim())) {
            return;
        }
        Sound sound = Names.sound(name);
        if (sound == null) {
            return;
        }
        Platform.runFor(player, () -> {
            if (player.isOnline()) {
                player.playSound(player.getLocation(), sound, 1F, pitch);
            }
        });
    }
}
