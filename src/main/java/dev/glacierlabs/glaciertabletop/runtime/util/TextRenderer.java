package dev.glacierlabs.glaciertabletop.runtime.util;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class TextRenderer {
    private static final long PLACEHOLDER_WARNING_INTERVAL_MILLIS = 60_000L;

    private final JavaPlugin plugin;
    private final AtomicLong nextPlaceholderWarning = new AtomicLong();

    public TextRenderer(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public String color(String input) {
        return LegacyColors.color(input);
    }

    public List<String> color(List<String> input) {
        if (input == null) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>(input.size());
        for (String line : input) {
            result.add(color(line));
        }
        return result;
    }

    public String render(Player player, String input) {
        if (input == null) {
            return null;
        }
        String rendered = input;
        if (Bukkit.isPrimaryThread() && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
                rendered = PlaceholderAPI.setPlaceholders(player, rendered);
            } catch (RuntimeException | LinkageError error) {
                warnPlaceholderFailure(error);
            }
        }
        if (player != null) {
            rendered = rendered
                    .replace("%player_name%", player.getName())
                    .replace("%player_displayname%", player.getDisplayName());
        }
        return color(rendered);
    }

    public List<String> render(Player player, List<String> input) {
        if (input == null) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>(input.size());
        for (String line : input) {
            result.add(render(player, line));
        }
        return result;
    }

    private void warnPlaceholderFailure(Throwable error) {
        long now = System.currentTimeMillis();
        long next = nextPlaceholderWarning.get();
        if (now < next || !nextPlaceholderWarning.compareAndSet(
                next, now + PLACEHOLDER_WARNING_INTERVAL_MILLIS
        )) {
            return;
        }
        plugin.getLogger().warning("PlaceholderAPI could not render text: " + error.getMessage());
    }
}
