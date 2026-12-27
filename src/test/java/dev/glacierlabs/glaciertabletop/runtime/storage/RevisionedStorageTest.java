package dev.glacierlabs.glaciertabletop.runtime.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevisionedStorageTest {
    @TempDir Path directory;

    @Test
    void sqliteUsesThePersistedRevisionAcrossIndependentClients() {
        SQLiteDataSource source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + directory.resolve("cases.db"));
        SqlDataStore first = new SqlDataStore(source, StorageBackend.SQLITE);
        SqlDataStore second = new SqlDataStore(source, StorageBackend.SQLITE);
        first.createSchema();
        first.save("cases", "legacy", Collections.singletonMap("value", "before"));

        assertTrue(first.compareAndSet("cases", "legacy", DataStore.LEGACY_REVISION, record("one")));
        assertFalse(second.compareAndSet("cases", "legacy", DataStore.LEGACY_REVISION, record("two")));
        assertTrue(second.compareAndSet("cases", "legacy", "one", record("two")));
        assertFalse(first.compareAndSet("cases", "legacy", "one", record("three")));
        assertFalse(first.compareAndSet("cases", "missing", DataStore.LEGACY_REVISION, record("one")));
        assertTrue(first.compareAndSet("cases", "new", null, record("one")));
        assertFalse(second.compareAndSet("cases", "new", null, record("two")));
        assertEquals(record("two"), first.load("cases", "legacy").get());
    }

    @Test
    void confirmedWritesSurfaceStorageFailure() {
        try (WriteBehindDataStore writer = new WriteBehindDataStore(
                new UnavailableDataStore("offline"), Logger.getAnonymousLogger())) {
            assertThrows(IllegalStateException.class, () -> writer.compareAndSet("cases", "new", null, record("one")));
        }
    }

    private static Map<String, Object> record(String revision) {
        return Collections.singletonMap(DataStore.REVISION, revision);
    }
}
