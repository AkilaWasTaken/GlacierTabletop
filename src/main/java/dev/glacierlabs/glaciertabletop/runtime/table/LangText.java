package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.util.LegacyColors;
import dev.glacierlabs.glaciertabletop.runtime.util.ModuleText;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LangText implements TableText {
    private final ConfigurationSection section;
    private final Map<String, String> fixed = new ConcurrentHashMap<>();

    public LangText(ConfigurationSection section) {
        this.section = section;
    }

    @Override
    public String get(String key, String... replacements) {
        if (replacements.length > 0) {
            return read(key, replacements);
        }
        String text = fixed.get(key);
        if (text == null) {
            text = read(key);
            if (text.indexOf('/') < 0) {
                fixed.put(key, text);
            }
        }
        return text;
    }

    private String read(String key, String... replacements) {
        String raw = section == null ? null : section.getString(key);
        return raw == null ? key : LegacyColors.color(ModuleText.fill(raw, replacements));
    }
}
