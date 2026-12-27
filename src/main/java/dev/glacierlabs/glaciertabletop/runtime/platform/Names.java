package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;

import java.lang.reflect.Field;
import java.util.Locale;

public final class Names {
    private Names() {
    }

    public static Sound sound(String name) {
        Object value = constant(Sound.class, normalize(name));
        return value instanceof Sound ? (Sound) value : null;
    }

    public static Sound soundOrThrow(String name) {
        Sound sound = sound(name);
        if (sound == null) {
            throw new IllegalArgumentException("Unknown sound " + name);
        }
        return sound;
    }

    public static Sound sound(String name, Sound fallback) {
        Sound sound = name == null ? null : sound(name);
        return sound == null ? fallback : sound;
    }

    public static Enchantment glow() {
        return Enchantment.getByKey(NamespacedKey.minecraft("unbreaking"));
    }

    private static Object constant(Class<?> type, String name) {
        if (name.isEmpty()) {
            return null;
        }
        try {
            Field field = type.getField(name);
            return field.get(null);
        } catch (NoSuchFieldException | IllegalAccessException missing) {
            return null;
        }
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    }
}
