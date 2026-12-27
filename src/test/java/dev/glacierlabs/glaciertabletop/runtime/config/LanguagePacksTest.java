package dev.glacierlabs.glaciertabletop.runtime.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LanguagePacksTest {
    private static final Pattern PLACEHOLDERS = Pattern.compile("\\{[^{}]+}|%[A-Za-z0-9_:-]+%");
    private static final List<String> MODULES = Arrays.asList("core", "global");

    @Test
    void everyModuleShipsAnEnglishFileWithASchemaVersion() throws Exception {
        for (String module : MODULES) {
            YamlConfiguration english = read("en", module);
            assertTrue(english.getInt("schema-version") > 0, module);
            assertFalse(english.getKeys(true).isEmpty(), module);
        }
    }

    @Test
    void onlyEnglishIsBundled() throws Exception {
        for (String locale : Arrays.asList("es", "pt", "fr", "ru", "tr")) {
            assertNull(LanguagePacksTest.class.getResource("/lang/" + locale + "/global.yml"), locale);
        }
    }

    @Test
    void placeholdersAreWellFormed() throws Exception {
        for (String module : MODULES) {
            YamlConfiguration english = read("en", module);
            for (String key : english.getKeys(true)) {
                Object value = english.get(key);
                if (value instanceof String || value instanceof List) {
                    String text = String.valueOf(value);
                    int open = text.length() - text.replace("{", "").length();
                    int close = text.length() - text.replace("}", "").length();
                    assertEquals(open, close, module + "/" + key);
                    assertTrue(tokens(text).keySet().stream().allMatch(token -> !token.contains(" ")),
                            module + "/" + key);
                }
            }
        }
    }

    @Test
    void noKeyIsReadAsABoolean() throws Exception {
        for (String module : MODULES) {
            for (String key : read("en", module).getKeys(true)) {
                for (String part : key.split("\\.")) {
                    assertFalse(part.equals("true") || part.equals("false"), module + "/" + key);
                }
            }
        }
    }


    private static YamlConfiguration read(String locale, String module) throws Exception {
        String path = "/lang/" + locale + "/" + module + ".yml";
        try (InputStream stream = LanguagePacksTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(reader);
                return yaml;
            }
        }
    }

    private static Map<String, Integer> tokens(String input) {
        Map<String, Integer> placeholders = new HashMap<>();
        Matcher matcher = PLACEHOLDERS.matcher(input);
        while (matcher.find()) {
            placeholders.merge(matcher.group(), 1, Integer::sum);
        }
        return placeholders;
    }
}
