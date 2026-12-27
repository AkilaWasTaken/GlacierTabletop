package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.config.YamlFile;
import dev.glacierlabs.glaciertabletop.runtime.util.ModuleText;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

final class CoreText {
    private final YamlFile messages;
    private final TextRenderer renderer;

    CoreText(YamlFile messages, TextRenderer renderer) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
    }

    TextRenderer renderer() {
        return renderer;
    }

    String raw(String key, String fallback, String... values) {
        String template = messages.get().getString("messages." + key);
        return fill(template == null ? fallback : template, values);
    }

    List<String> rawList(String key, List<String> fallback, String... values) {
        String path = "messages." + key;
        List<String> template = messages.get().isList(path) ? messages.get().getStringList(path) : fallback;
        List<String> filled = new ArrayList<>(template.size());
        for (String line : template) {
            filled.add(fill(line, values));
        }
        return Collections.unmodifiableList(filled);
    }

    String color(String key, String fallback, String... values) {
        return renderer.color(raw(key, fallback, values));
    }

    String colorRaw(String raw) {
        return renderer.color(raw == null ? "" : raw);
    }

    void send(CommandSender sender, String key, String fallback, String... values) {
        String line = raw(key, fallback, values);
        if (line.isEmpty()) {
            return;
        }
        sender.sendMessage(sender instanceof Player
                ? renderer.render((Player) sender, line)
                : renderer.color(line));
    }

    static String fill(String template, String... values) {
        return ModuleText.fill(template, values);
    }
}
