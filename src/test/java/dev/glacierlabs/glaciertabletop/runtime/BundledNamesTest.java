package dev.glacierlabs.glaciertabletop.runtime;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledNamesTest {
    private static final Set<String> MATERIAL_KEYS = new HashSet<>(Arrays.asList("material", "icon", "item", "head-material"));
    private static final Set<String> SOUND_KEYS = new HashSet<>(Arrays.asList(
            "sound", "success", "deny", "pay", "receive", "buy", "open", "click"));
    private static final Set<String> PARTICLE_KEYS = new HashSet<>(Arrays.asList(
            "particle"));
    private static final Set<String> ENTITY_KEYS = new HashSet<>(Arrays.asList("entity"));
    private static final Set<String> NONE = new HashSet<>(Arrays.asList("NONE", "AIR", ""));

    @Test
    void everyBundledNameExistsOnMinecraft113() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String resource : bundledYaml()) {
            YamlConfiguration yaml = load(resource);
            for (String path : yaml.getKeys(true)) {
                Object value = yaml.get(path);
                if (value instanceof ConfigurationSection) {
                    continue;
                }
                String key = path.substring(path.lastIndexOf('.') + 1);
                boolean inMaterials = path.contains("materials.");
                boolean inSounds = path.startsWith("sounds.") || path.contains(".sounds.") || key.equals("sound");
                if (!inMaterials && (inSounds || SOUND_KEYS.contains(key)) && !path.startsWith("messages.")
                        && !path.startsWith("permissions.") && !path.contains(".message")) {
                    check(problems, resource, path, value, name -> enumHas(Sound.class, name));
                }
                if (MATERIAL_KEYS.contains(key) || inMaterials) {
                    check(problems, resource, path, value, name -> Material.matchMaterial(name) != null);
                }
                if (PARTICLE_KEYS.contains(key)) {
                    check(problems, resource, path, value, name -> enumHas(Particle.class, name));
                }
                if (ENTITY_KEYS.contains(key)) {
                    check(problems, resource, path, value, name -> enumHas(EntityType.class, name));
                }
                if (key.equals("enchantments") && value instanceof List) {
                    for (Object raw : (List<?>) value) {
                        String name = String.valueOf(raw).split(":")[0];
                        if (!enchantmentExists(name)) {
                            problems.add(resource + " " + path + ": " + name);
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> "Names that don't exist on 1.13.2:\n" + String.join("\n", problems));
    }

    private interface NameCheck {
        boolean exists(String name);
    }

    private static void check(List<String> problems, String resource, String path, Object value, NameCheck check) {
        if (!(value instanceof String)) {
            return;
        }
        String name = ((String) value).trim().toUpperCase(Locale.ROOT);
        if (NONE.contains(name)) {
            return;
        }
        if (!check.exists(name)) {
            problems.add(resource + " " + path + ": " + value);
        }
    }

    private static <E extends Enum<E>> boolean enumHas(Class<E> type, String name) {
        try {
            Enum.valueOf(type, name);
            return true;
        } catch (IllegalArgumentException missing) {
            return false;
        }
    }

    private static boolean enchantmentExists(String name) {
        try {
            return org.bukkit.enchantments.Enchantment.class.getField(name.trim().toUpperCase(Locale.ROOT)) != null;
        } catch (NoSuchFieldException missing) {
            return false;
        }
    }

    private static List<String> bundledYaml() throws Exception {
        Path root = Paths.get("src", "main", "resources");
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".yml"))
                    .filter(path -> !path.getFileName().toString().equals("plugin.yml"))
                    .map(path -> root.relativize(path).toString().replace('\\', '/'))
                    .filter(path -> !path.startsWith("lang/"))
                    .collect(Collectors.toList());
        }
    }

    private static YamlConfiguration load(String resource) throws Exception {
        try (InputStream stream = BundledNamesTest.class.getClassLoader().getResourceAsStream(resource)) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return yaml;
        }
    }
}
