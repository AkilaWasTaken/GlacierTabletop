package dev.glacierlabs.glaciertabletop.runtime.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledYamlTest {
    @Test
    void noBundledFileHasEmptySections() throws Exception {
        int checked = 0;
        for (String folder : new String[]{"modules", "lang/en"}) {
            URL url = BundledYamlTest.class.getResource("/" + folder);
            assertNotNull(url, folder);
            File[] files = new File(url.toURI()).listFiles((dir, name) -> name.endsWith(".yml"));
            assertNotNull(files, folder);
            for (File file : files) {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
                for (String key : yaml.getKeys(true)) {
                    assertNotNull(yaml.get(key), folder + "/" + file.getName() + ": " + key + " is empty");
                }
                checked++;
            }
        }
        assertTrue(checked >= 13, "expected the bundled module and language files");
    }

    @Test
    void noBundledFileRepeatsAKey() throws Exception {
        java.util.List<String> repeated = new java.util.ArrayList<>();
        try (java.util.stream.Stream<java.nio.file.Path> files =
                     Files.walk(java.nio.file.Paths.get("src/main/resources"))) {
            for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files
                    .filter(path -> path.toString().endsWith(".yml"))::iterator) {
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                collectRepeats(new org.yaml.snakeyaml.Yaml().compose(new java.io.StringReader(text)),
                        file.toString(), repeated);
            }
        }
        assertTrue(repeated.isEmpty(), () -> "Repeated keys:\n" + String.join("\n", repeated));
    }

    private static void collectRepeats(org.yaml.snakeyaml.nodes.Node node, String where, java.util.List<String> out) {
        if (node instanceof org.yaml.snakeyaml.nodes.MappingNode) {
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (org.yaml.snakeyaml.nodes.NodeTuple tuple : ((org.yaml.snakeyaml.nodes.MappingNode) node).getValue()) {
                String key = tuple.getKeyNode() instanceof org.yaml.snakeyaml.nodes.ScalarNode
                        ? ((org.yaml.snakeyaml.nodes.ScalarNode) tuple.getKeyNode()).getValue() : null;
                if (key != null && !seen.add(key)) {
                    out.add(where + ": " + key + " (line " + (tuple.getKeyNode().getStartMark().getLine() + 1) + ")");
                }
                collectRepeats(tuple.getValueNode(), where, out);
            }
        } else if (node instanceof org.yaml.snakeyaml.nodes.SequenceNode) {
            for (org.yaml.snakeyaml.nodes.Node item : ((org.yaml.snakeyaml.nodes.SequenceNode) node).getValue()) {
                collectRepeats(item, where, out);
            }
        }
    }
}
