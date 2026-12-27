package dev.glacierlabs.glaciertabletop.runtime.storage;

import dev.glacierlabs.glaciertabletop.testsupport.BukkitTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StorageEngineTest {
    @TempDir
    Path dataFolder;

    @Test
    void invalidBackendLeavesOnlyStorageUnavailable() throws Exception {
        assertUnavailable("schema-version: 1\nbackend: sqllite\n");
    }

    @Test
    void malformedConfigDoesNotSilentlyOpenDefaultDatabase() throws Exception {
        assertUnavailable("schema-version: 1\nbackend: [sqlite\n");
    }

    private void assertUnavailable(String yaml) throws Exception {
        Path config = Files.write(dataFolder.resolve("storage.yml"), yaml.getBytes(StandardCharsets.UTF_8));
        try (StorageEngine engine = StorageEngine.start(BukkitTestServer.plugin(dataFolder.toFile()))) {
            assertFalse(engine.isAvailable());
            assertThrows(StorageUnavailableException.class, () -> engine.store().load("test", "record"));
        }
        assertFalse(Files.exists(dataFolder.resolve("storage.db")));
        assertEquals(yaml, new String(Files.readAllBytes(config), StandardCharsets.UTF_8));
    }
}
