package dev.glacierlabs.glaciertabletop.runtime.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageKeysTest {
    private static final Path MODULES = Paths.get("src/main/java/dev/glacierlabs/glaciertabletop/runtime/modules");
    private static final Pattern LOOKUP = Pattern.compile(
            "(?:text|lang)\\.(?:raw|list|send|sendLines|color|broadcastAll)\\((?:[a-zA-Z]+, )?\"([a-z0-9.-]+)\"(?! \\+)");
    private static final Pattern TABLE_TEXT = Pattern.compile("(?:text|text\\(\\)|lang)\\.get\\(\"([a-z0-9.-]+)\"(?! \\+)");
    private static final Pattern REFUSAL = Pattern.compile("(?:Refusal\\.of|new Refusal|fail)\\(\"([a-z-]+)\"");
    private static final Pattern TERNARY = Pattern.compile("\\? \"([a-z][a-z0-9.-]+)\" : \"([a-z][a-z0-9.-]+)\"");

    @Test
    void everyLiteralMessageKeyExistsInTheEnglishFile() throws Exception {
        List<String> missing = new ArrayList<>();
        for (String module : moduleFolders()) {
            if (MessageKeysTest.class.getClassLoader().getResource("lang/en/" + module + ".yml") == null) {
                continue;
            }
            YamlConfiguration lang = load("lang/en/" + module + ".yml");
            for (Path source : sources(MODULES.resolve(module))) {
                String code = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
                check(lang, module, source, LOOKUP.matcher(code), 1, missing);
                Matcher ternary = TERNARY.matcher(code);
                while (ternary.find()) {
                    for (int group = 1; group <= 2; group++) {
                        String key = ternary.group(group);
                        if (key.contains(".") && !lang.contains("messages." + key)) {
                            missing.add(module + ": " + key + " (" + source.getFileName() + ")");
                        }
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), () -> "Message keys used in code but missing:\n" + String.join("\n", missing));
    }

    @Test
    void everyTableMessageAndRefusalExists() throws Exception {
        YamlConfiguration lang = load("lang/en/tables.yml");
        List<Path> files = new ArrayList<>(sources(MODULES.resolveSibling("table")));
        files.removeIf(source -> source.endsWith("GameView.java"));
        files.addAll(sources(MODULES.resolve("tables")));
        List<String> missing = new ArrayList<>();
        int refusals = 0;
        for (Path source : files) {
            String code = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
            check(lang, "tables", source, TABLE_TEXT.matcher(code), 1, missing);
            Matcher refusal = REFUSAL.matcher(code);
            while (refusal.find()) {
                refusals++;
                if (!lang.contains("messages.lobby." + refusal.group(1))) {
                    missing.add("tables: lobby." + refusal.group(1) + " (" + source.getFileName() + ")");
                }
            }
        }
        assertTrue(refusals > 20, "the pattern no longer finds the refusals");
        assertTrue(missing.isEmpty(), () -> "Message keys used in code but missing:\n" + String.join("\n", missing));
    }

    private static List<String> moduleFolders() throws Exception {
        try (Stream<Path> folders = Files.list(MODULES)) {
            return folders.filter(Files::isDirectory).map(path -> path.getFileName().toString())
                    .filter(name -> !name.equals("core")).sorted().collect(Collectors.toList());
        }
    }

    private static void check(YamlConfiguration lang, String module, Path source, Matcher matcher, int group,
                              List<String> missing) {
        while (matcher.find()) {
            String key = matcher.group(group);
            if (!lang.contains("messages." + key)) {
                missing.add(module + ": " + key + " (" + source.getFileName() + ")");
            }
        }
    }

    private static List<Path> sources(Path root) throws Exception {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".java")).collect(Collectors.toList());
        }
    }

    private static YamlConfiguration load(String path) throws Exception {
        try (InputStream stream = MessageKeysTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return yaml;
        }
    }
}
