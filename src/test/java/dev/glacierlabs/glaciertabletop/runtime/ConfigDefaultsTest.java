package dev.glacierlabs.glaciertabletop.runtime;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDefaultsTest {
    private static final String BASE = "dev.glacierlabs.glaciertabletop.runtime.modules.";
    private static final List<String[]> CONFIGS = Arrays.asList(new String[][]{
            {"core.CoreConfig", "core"}
    });

    @Test
    void javaDefaultsMatchTheBundledFiles() throws Exception {
        List<String> differences = new ArrayList<>();
        for (String[] entry : CONFIGS) {
            Class<?> type = Class.forName(BASE + entry[0]);
            Object defaults = load(type, new YamlConfiguration(), new YamlConfiguration());
            Object bundled = load(type, yaml("modules/" + entry[1] + ".yml"), yaml("lang/en/" + entry[1] + ".yml"));
            compare(entry[1], defaults, bundled, differences, 0);
        }
        assertTrue(differences.isEmpty(),
                () -> "Java defaults differ from the bundled YAML:\n" + String.join("\n", differences));
    }

    private static Object load(Class<?> type, FileConfiguration config, FileConfiguration messages) throws Exception {
        for (Method method : type.getDeclaredMethods()) {
            if (!method.getName().equals("load") || !Modifier.isStatic(method.getModifiers())) {
                continue;
            }
            method.setAccessible(true);
            return method.getParameterCount() == 2 ? method.invoke(null, config, messages) : method.invoke(null, config);
        }
        for (java.lang.reflect.Constructor<?> constructor : type.getDeclaredConstructors()) {
            Class<?>[] parameters = constructor.getParameterTypes();
            if (parameters.length == 1 && parameters[0].isAssignableFrom(FileConfiguration.class)) {
                constructor.setAccessible(true);
                return constructor.newInstance(config);
            }
        }
        throw new IllegalStateException(type + " has no static load method or configuration constructor");
    }

    private static void compare(String path, Object a, Object b, List<String> out, int depth) throws Exception {
        if (Objects.equals(a, b) && (a == null || isValue(a))) {
            return;
        }
        if (a == null || b == null || isValue(a) || isValue(b) || depth > 6) {
            if (!Objects.equals(a, b)) {
                out.add("  " + path + ": java=" + a + " | yaml=" + b);
            }
            return;
        }
        if (a instanceof Collection && b instanceof Collection) {
            Collection<?> ca = (Collection<?>) a;
            Collection<?> cb = (Collection<?>) b;
            if (ca.isEmpty()) {
                return;
            }
            if (ca.size() != cb.size()) {
                out.add("  " + path + ": java has " + ca.size() + " entries, yaml has " + cb.size());
                return;
            }
            Iterator<?> ia = ca.iterator();
            Iterator<?> ib = cb.iterator();
            int index = 0;
            while (ia.hasNext()) {
                compare(path + "[" + index++ + "]", ia.next(), ib.next(), out, depth + 1);
            }
            return;
        }
        if (a instanceof Map && b instanceof Map) {
            Map<?, ?> ma = (Map<?, ?>) a;
            Map<?, ?> mb = (Map<?, ?>) b;
            if (ma.isEmpty()) {
                return;
            }
            if (!ma.keySet().equals(mb.keySet())) {
                out.add("  " + path + ": java keys " + ma.keySet() + " | yaml keys " + mb.keySet());
                return;
            }
            for (Object key : ma.keySet()) {
                compare(path + "." + key, ma.get(key), mb.get(key), out, depth + 1);
            }
            return;
        }
        if (a.getClass() != b.getClass()) {
            out.add("  " + path + ": different types");
            return;
        }
        for (Class<?> c = a.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                compare(path + "." + field.getName(), field.get(a), field.get(b), out, depth + 1);
            }
        }
    }

    private static boolean isValue(Object value) {
        return value instanceof CharSequence || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof Enum || value.getClass().isPrimitive()
                || value instanceof java.util.regex.Pattern;
    }

    private static YamlConfiguration yaml(String path) throws Exception {
        YamlConfiguration configuration = new YamlConfiguration();
        try (InputStream stream = ConfigDefaultsTest.class.getClassLoader().getResourceAsStream(path)) {
            if (stream != null) {
                configuration.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
        }
        return configuration;
    }
}
