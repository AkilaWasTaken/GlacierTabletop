package dev.glacierlabs.glaciertabletop.runtime;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.BuiltInModules;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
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
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationResourcesTest {
    private static final List<String> MODULES = bundledModules();
    private static final Path JAVA_ROOT = Paths.get("src/main/java/dev/glacierlabs/glaciertabletop");
    private static final Pattern PERMISSION = Pattern.compile("glaciertabletop\\.(?:manage|members)\\.[a-z0-9_.-]*[a-z0-9](?![a-z0-9_.-])");
    private static final Pattern COMMAND_NAME = Pattern.compile(
            "(?:super|new BaseCommand)\\(\"([a-z]+)\", (?:messages|context\\.getCommandMessages\\(\\))\\)");
    private static final Pattern KEBAB = Pattern.compile("[a-z0-9-]+");

    @Test
    void everyModuleHasVersionedYaml() throws Exception {
        for (String moduleId : MODULES) {
            YamlConfiguration configuration = load("modules/" + moduleId + ".yml");
            assertEquals(1, configuration.getInt("schema-version"), () -> moduleId + " should be schema 1");
        }
    }

    @Test
    void everyModuleWithMessagesHasAnEnglishLangFile() throws Exception {
        for (String moduleId : MODULES) {
            YamlConfiguration lang = load("lang/en/" + moduleId + ".yml");
            assertEquals(1, lang.getInt("schema-version"), () -> moduleId + " lang should be schema 1");
            assertNotNull(lang.getConfigurationSection("messages"), () -> moduleId + " lang has no messages section");
        }
        assertNotNull(load("lang/en/global.yml").getConfigurationSection("messages"));
    }

    @Test
    void moduleStateDefaultsMatchOptionalModules() throws Exception {
        YamlConfiguration configuration = load("modules.yml");
        assertEquals(1, configuration.getInt("schema-version"));
        for (String moduleId : MODULES) {
            if (ModuleIds.CORE.equals(moduleId)) {
                assertTrue(!configuration.contains("modules." + moduleId, true));
            } else {
                assertTrue(configuration.contains("modules." + moduleId, true),
                        () -> "modules.yml is missing " + moduleId);
            }
        }
        assertEquals(MODULES.size() - 1,
                configuration.getConfigurationSection("modules").getKeys(false).size());
    }

    @Test
    void globalAndPluginYamlAreValid() throws Exception {
        YamlConfiguration settings = load("settings.yml");
        assertEquals(1, settings.getInt("schema-version"));
        assertTrue(settings.isString("locale"));
        assertTrue(settings.isString("time-zone"));
        assertTrue(load("storage.yml").isString("backend"));

        try (InputStream stream = resource("plugin.yml")) {
            PluginDescriptionFile description = new PluginDescriptionFile(stream);
            assertEquals("GlacierTabletop", description.getName());
            assertEquals("dev.glacierlabs.glaciertabletop.GlacierTabletop", description.getMain());
            assertEquals(commandNamesInSource(), new TreeSet<>(description.getCommands().keySet()));
        }
    }

    @Test
    void everyPermissionInUseIsDeclared() throws Exception {
        Set<String> declared = new HashSet<>();
        try (InputStream stream = resource("plugin.yml")) {
            java.util.Map<?, ?> plugin = (java.util.Map<?, ?>) new org.yaml.snakeyaml.Yaml().load(stream);
            java.util.Map<?, ?> permissions = (java.util.Map<?, ?>) plugin.get("permissions");
            for (java.util.Map.Entry<?, ?> permission : permissions.entrySet()) {
                declared.add(String.valueOf(permission.getKey()));
                Object children = ((java.util.Map<?, ?>) permission.getValue()).get("children");
                if (children instanceof java.util.Map) {
                    for (Object child : ((java.util.Map<?, ?>) children).keySet()) {
                        declared.add(String.valueOf(child));
                    }
                }
            }
        }
        Set<String> used = new TreeSet<>();
        for (Path source : files(JAVA_ROOT, ".java")) {
            collect(PERMISSION, read(source), used);
        }
        for (Path config : files(Paths.get("src/main/resources/modules"), ".yml")) {
            collect(PERMISSION, read(config), used);
        }
        used.removeAll(declared);
        assertTrue(used.isEmpty(), () -> "Permissions used but missing from plugin.yml: " + used);
    }

    @Test
    void bundledKeysAreLowercaseKebabCase() throws Exception {
        List<String> problems = new ArrayList<>();
        List<Path> yaml = files(Paths.get("src/main/resources"), ".yml");
        for (Path file : yaml) {
            if (file.getFileName().toString().equals("plugin.yml")) {
                continue;
            }
            YamlConfiguration configuration = new YamlConfiguration();
            configuration.loadFromString(read(file));
            for (String path : configuration.getKeys(true)) {
                for (String part : path.split("\\.")) {
                    if (!KEBAB.matcher(part).matches()) {
                        problems.add(file + ": " + path);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> "Keys that aren't kebab-case:\n" + String.join("\n", problems));
    }

    @Test
    void messagesUseNamedTokensOnly() throws Exception {
        Pattern legacy = Pattern.compile("\\{[0-9]}");
        List<String> problems = new ArrayList<>();
        for (Path file : files(Paths.get("src/main/resources"), ".yml")) {
            Matcher matcher = legacy.matcher(read(file));
            if (matcher.find()) {
                problems.add(file + ": " + matcher.group());
            }
        }
        assertTrue(problems.isEmpty(), () -> "Numbered tokens left in:\n" + String.join("\n", problems));
    }

    @Test
    void singleUsageCommandsMatchPluginYaml() throws Exception {
        Pattern usage = Pattern.compile("withUsage\\(\"([^\"]+)\"(, \"[^\"]+\")*\\)");
        java.util.Map<?, ?> commands;
        try (InputStream stream = resource("plugin.yml")) {
            commands = (java.util.Map<?, ?>) ((java.util.Map<?, ?>) new org.yaml.snakeyaml.Yaml().load(stream))
                    .get("commands");
        }
        List<String> problems = new ArrayList<>();
        for (Path source : files(JAVA_ROOT.resolve("runtime/modules"), ".java")) {
            Matcher matcher = usage.matcher(read(source));
            while (matcher.find()) {
                if (matcher.group(2) != null) {
                    problems.add(source.getFileName() + " has more than one usage line: " + matcher.group());
                    continue;
                }
                String label = matcher.group(1).split(" ")[0];
                Object declared = ((java.util.Map<?, ?>) commands.get(label)).get("usage");
                if (!("/" + matcher.group(1)).equals(declared)) {
                    problems.add(label + ": code says /" + matcher.group(1) + ", plugin.yml says " + declared);
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    private static Set<String> commandNamesInSource() throws Exception {
        Set<String> names = new TreeSet<>();
        BuiltInModules.GAMES.forEach(game -> names.add(game.getId()));
        for (Path source : files(JAVA_ROOT.resolve("runtime/modules"), ".java")) {
            collect(COMMAND_NAME, read(source), names, 1);
        }
        return names;
    }

    private static void collect(Pattern pattern, String text, Set<String> into) {
        collect(pattern, text, into, 0);
    }

    private static void collect(Pattern pattern, String text, Set<String> into, int group) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            into.add(matcher.group(group));
        }
    }

    private static List<Path> files(Path root, String extension) throws Exception {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(extension)).collect(Collectors.toList());
        }
    }

    private static String read(Path path) throws Exception {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    void bundledTextUsesOnlyTheFrostedSteelPalette() throws Exception {
        Set<String> palette = new HashSet<>(Arrays.asList(
                "#a0b4c8", "#647f9c", "#e2e8f0", "#25374d", "#151f2c", "#94a3b8"));
        Set<String> found = new HashSet<>();
        Pattern color = Pattern.compile("(?i)(?<!&)[&\u00a7](#[0-9a-f]{6}|[0-9a-f])(?![a-z0-9]+;)");

        try (Stream<Path> resources = Files.walk(Paths.get("src/main/resources"))) {
            List<Path> configs = resources.filter(path -> path.toString().endsWith(".yml"))
                    .collect(Collectors.toList());
            for (Path config : configs) {
                String text = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
                Matcher matcher = color.matcher(text);
                while (matcher.find()) {
                    String code = matcher.group(1).toLowerCase(Locale.ROOT);
                    assertTrue(palette.contains(code), () -> config + " uses " + matcher.group());
                    found.add(code);
                }
            }
        }
        assertEquals(palette, found);
    }

    private static YamlConfiguration load(String path) throws Exception {
        try (InputStream stream = resource(path)) {
            assertNotNull(stream, () -> path + " is missing");
            YamlConfiguration configuration = new YamlConfiguration();
            configuration.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return configuration;
        }
    }

    private static InputStream resource(String path) {
        return ConfigurationResourcesTest.class.getClassLoader().getResourceAsStream(path);
    }

    private static List<String> bundledModules() {
        List<String> ids = new java.util.ArrayList<>();
        for (java.lang.reflect.Field field : ModuleIds.class.getFields()) {
            try {
                String id = (String) field.get(null);
                if (java.nio.file.Files.isDirectory(Paths.get("src/main/java/dev/glacierlabs/glaciertabletop/runtime/modules", id))) {
                    ids.add(id);
                }
            } catch (IllegalAccessException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
        return ids;
    }
}
