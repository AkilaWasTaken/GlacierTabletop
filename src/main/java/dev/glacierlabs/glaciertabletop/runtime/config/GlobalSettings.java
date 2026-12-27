package dev.glacierlabs.glaciertabletop.runtime.config;

import dev.glacierlabs.glaciertabletop.runtime.util.TimeText;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.Objects;

public final class GlobalSettings {
    private final JavaPlugin plugin;
    private volatile YamlFile file;
    private volatile String locale;
    private volatile YamlFile messages;

    public GlobalSettings(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        reload();
    }

    public synchronized void reload() {
        YamlFile settings = new YamlFile(plugin, "settings.yml");
        String resolved = resolveLocale(settings.get());
        YamlFile language = new YamlFile(plugin, "lang/" + resolved + "/global.yml");
        TimeText.configure(settings.get().getString("date-format"),
                settings.get().getString("time-zone"));
        this.file = settings;
        this.locale = resolved;
        this.messages = language;
    }

    public FileConfiguration get() {
        return file.get();
    }

    public String getLocale() {
        return locale;
    }

    public FileConfiguration getMessages() {
        return messages.get();
    }

    private static String resolveLocale(FileConfiguration config) {
        String value = config.getString("locale", "en");
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? "en" : normalized;
    }
}
