package dev.glacierlabs.glaciertabletop.runtime.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Locale;

public final class ModuleStateStore {
    private static final String MODULES_PATH = "modules.";

    private final YamlFile file;

    public ModuleStateStore(JavaPlugin plugin) {
        this.file = new YamlFile(plugin, "modules.yml");
        migrateLegacyIds(plugin);
    }

    public boolean isEnabled(String moduleId) {
        return file.get().getBoolean(MODULES_PATH + canonicalId(moduleId));
    }

    public void setEnabled(String moduleId, boolean enabled) {
        file.get().set(MODULES_PATH + canonicalId(moduleId), enabled);
        file.save();
    }

    private void migrateLegacyIds(JavaPlugin plugin) {
        ConfigurationSection modules = file.get().getConfigurationSection("modules");
        if (modules == null) {
            return;
        }

        boolean changed = false;
        for (String oldId : new ArrayList<>(modules.getKeys(false))) {
            String canonical = canonicalId(oldId);
            if (canonical.isEmpty() || oldId.equals(canonical)) {
                continue;
            }
            if (!modules.contains(canonical, true)) {
                modules.set(canonical, modules.get(oldId));
            }
            modules.set(oldId, null);
            changed = true;
        }

        if (changed) {
            file.save();
            plugin.getLogger().info("Migrated legacy module IDs in modules.yml.");
        }
    }

    private static String canonicalId(String moduleId) {
        return moduleId == null ? "" : moduleId.trim().toLowerCase(Locale.ROOT);
    }
}
