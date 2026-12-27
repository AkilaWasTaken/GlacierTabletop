package dev.glacierlabs.glaciertabletop.runtime.config;

import dev.glacierlabs.glaciertabletop.testsupport.BukkitTestServer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleStateStoreTest {
    @TempDir
    Path dataFolder;

    @Test
    void preservesDisabledModulesFromMixedCaseLegacyConfigs() throws Exception {
        Path modules = writeModules("FILE-VERSION: '1'\nmodules:\n  Freeze: false\n");
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder.toFile());

        assertFalse(new ModuleStateStore(plugin).isEnabled("freeze"));
        assertFalse(new ModuleStateStore(plugin).isEnabled("freeze"));
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(modules.toFile());
        assertTrue(saved.isBoolean("modules.freeze"));
        assertFalse(saved.contains("modules.Freeze"));
    }

    @Test
    void explicitCanonicalValueTakesPrecedenceOverAConflictingLegacyEntry() throws Exception {
        Path modules = writeModules("schema-version: 1\nmodules:\n  Freeze: false\n  freeze: true\n");
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder.toFile());

        assertTrue(new ModuleStateStore(plugin).isEnabled("freeze"));
        assertFalse(YamlConfiguration.loadConfiguration(modules.toFile()).contains("modules.Freeze"));
    }

    @Test
    void malformedModuleConfigIsKeptWhenAnUpdateCannotBeApplied() throws Exception {
        String invalidYaml = "schema-version: 1\nmodules:\n  freeze: [true\n";
        Path modules = writeModules(invalidYaml);
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder.toFile());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new ModuleStateStore(plugin).setEnabled("freeze", false));
        assertTrue(failure.getMessage().contains("modules.yml"));
        assertEquals(invalidYaml, new String(Files.readAllBytes(modules), StandardCharsets.UTF_8));
    }

    private Path writeModules(String contents) throws Exception {
        return Files.write(dataFolder.resolve("modules.yml"), contents.getBytes(StandardCharsets.UTF_8));
    }
}
