package dev.glacierlabs.glaciertabletop.runtime.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class YamlFile {
    private final JavaPlugin plugin;
    private final String resourcePath;
    private final File file;
    private FileConfiguration configuration;
    private int bundledSchemaVersion;

    public YamlFile(JavaPlugin plugin, String resourcePath) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.resourcePath = normalize(resourcePath);
        this.file = new File(plugin.getDataFolder(), this.resourcePath.replace('/', File.separatorChar));
        load();
    }

    public YamlFile(FileConfiguration configuration) {
        this.plugin = null;
        this.resourcePath = "test";
        this.file = null;
        this.configuration = Objects.requireNonNull(configuration, "configuration");
    }

    public FileConfiguration get() {
        return configuration;
    }

    private InputStream englishFallback() {
        String[] parts = resourcePath.split("/", 3);
        if (parts.length != 3 || !parts[0].equals("lang") || parts[1].equals("en")) {
            return null;
        }
        return plugin.getResource("lang/en/" + parts[2]);
    }

    public boolean containsExplicitly(String path) {
        return configuration.contains(path, true);
    }

    private void reload() {
        YamlConfiguration loaded = new YamlConfiguration();
        try {
            loaded.load(file);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException("Could not read " + resourcePath, exception);
        }
        configuration = loaded;
        applyBundledDefaults();
    }

    public void save() {
        if (file == null) {
            return;
        }
        try {
            configuration.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save " + resourcePath, exception);
        }
    }

    private void load() {
        if (!file.exists()) {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IllegalStateException("Could not create directory for " + resourcePath);
            }

            boolean hasBundledResource;
            try (InputStream stream = plugin.getResource(resourcePath)) {
                hasBundledResource = stream != null;
            } catch (IOException exception) {
                throw new IllegalStateException("Could not inspect bundled resource " + resourcePath, exception);
            }

            if (hasBundledResource) {
                plugin.saveResource(resourcePath, false);
            } else {
                try {
                    if (!file.createNewFile()) {
                        throw new IllegalStateException("Could not create " + resourcePath);
                    }
                } catch (IOException exception) {
                    throw new IllegalStateException("Could not create " + resourcePath, exception);
                }
            }
        }
        reload();
        validateSchemaVersion();
    }

    private void applyBundledDefaults() {
        try (InputStream bundled = plugin.getResource(resourcePath); InputStream english = englishFallback()) {
            YamlConfiguration defaults = readDefaults(english);
            YamlConfiguration localized = readDefaults(bundled);
            for (String key : localized.getKeys(true)) {
                if (!localized.isConfigurationSection(key)) {
                    defaults.set(key, localized.get(key));
                }
            }
            bundledSchemaVersion = defaults.getInt("schema-version", 0);
            configuration.setDefaults(defaults);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read defaults for " + resourcePath, exception);
        }
    }

    private static YamlConfiguration readDefaults(InputStream stream) {
        return stream == null ? new YamlConfiguration() : YamlConfiguration.loadConfiguration(
                new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    private void validateSchemaVersion() {
        if (bundledSchemaVersion <= 0) {
            return;
        }
        int installed = containsExplicitly("schema-version") && configuration.isInt("schema-version")
                ? configuration.getInt("schema-version") : -1;
        if (installed != bundledSchemaVersion) {
            plugin.getLogger().warning(resourcePath + " has schema-version " + (installed < 0 ? "missing" : installed)
                    + ", but this GlacierTabletop build expects " + bundledSchemaVersion
                    + ". Delete the file to get a fresh copy.");
        }
    }

    private static String normalize(String path) {
        String normalized = Objects.requireNonNull(path, "resourcePath").replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.trim().isEmpty() || normalized.contains("../")) {
            throw new IllegalArgumentException("Invalid resource path: " + path);
        }
        return normalized;
    }
}
