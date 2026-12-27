package dev.glacierlabs.glaciertabletop.runtime.commands;

import dev.glacierlabs.glaciertabletop.runtime.config.GlobalSettings;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import org.bukkit.command.CommandSender;

import java.util.Objects;

public final class CommandMessages {
    private final GlobalSettings settings;
    private final TextRenderer text;

    public CommandMessages(GlobalSettings settings, TextRenderer text) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.text = Objects.requireNonNull(text, "text");
    }

    public String get(String path, String fallback) {
        String value = settings.getMessages().getString(path);
        return value == null || value.isEmpty() ? fallback : value;
    }

    public void reload() {
        settings.reload();
    }

    public String getLocale() {
        return settings.getLocale();
    }

    public String color(String value) {
        return text.color(value);
    }

    public void send(CommandSender sender, String path, String fallback) {
        String value = get(path, fallback);
        if (!value.isEmpty()) {
            sender.sendMessage(color(value));
        }
    }
}
