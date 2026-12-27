package dev.glacierlabs.glaciertabletop.runtime.storage;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class YamlDocumentCodec {
    private YamlDocumentCodec() {
    }

    static String encode(Map<String, Object> record) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Object> entry : record.entrySet()) {
            yaml.set(entry.getKey(), entry.getValue());
        }
        return yaml.saveToString();
    }

    static Map<String, Object> decode(String data) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(data);
        } catch (InvalidConfigurationException exception) {
            throw new IllegalStateException("Stored document is not valid YAML", exception);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (String key : yaml.getKeys(false)) {
            result.put(key, toValue(yaml.get(key)));
        }
        return result;
    }

    private static Object toValue(Object value) {
        if (value instanceof ConfigurationSection) {
            ConfigurationSection section = (ConfigurationSection) value;
            Map<String, Object> nested = new LinkedHashMap<>();
            for (String key : section.getKeys(false)) {
                nested.put(key, toValue(section.get(key)));
            }
            return nested;
        }
        if (value instanceof List) {
            List<Object> converted = new ArrayList<>();
            for (Object element : (List<?>) value) {
                converted.add(toValue(element));
            }
            return converted;
        }
        return value;
    }
}
