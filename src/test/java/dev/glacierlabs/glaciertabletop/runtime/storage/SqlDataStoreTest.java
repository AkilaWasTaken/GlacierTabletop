package dev.glacierlabs.glaciertabletop.runtime.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlDataStoreTest {
    @TempDir
    Path temporaryDirectory;

    private HikariDataSource pool;
    private SqlDataStore store;

    @BeforeEach
    void openStore() throws Exception {
        Class.forName("org.sqlite.JDBC");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:" + temporaryDirectory.resolve("storage.db"));
        config.setMaximumPoolSize(1);
        pool = new HikariDataSource(config);
        store = new SqlDataStore(pool, StorageBackend.SQLITE);
        store.createSchema();
    }

    @AfterEach
    void closeStore() {
        pool.close();
    }

    @Test
    void savesAndLoadsARecordByCollectionAndId() {
        store.save("points", "player-1", singleton("balance", 250L));

        Optional<Map<String, Object>> loaded = store.load("points", "player-1");
        assertTrue(loaded.isPresent());
        assertEquals(250L, ((Number) loaded.get().get("balance")).longValue());
    }

    @Test
    void savingTheSameIdTwiceReplacesTheRecord() {
        store.save("points", "player-1", singleton("balance", 100L));
        store.save("points", "player-1", singleton("balance", 200L));

        List<Map<String, Object>> all = store.loadAll("points");
        assertEquals(1, all.size());
        assertEquals(200L, ((Number) all.get(0).get("balance")).longValue());
    }

    @Test
    void loadReturnsEmptyForAnUnknownId() {
        assertFalse(store.load("points", "missing").isPresent());
    }

    @Test
    void deleteRemovesTheRecord() {
        store.save("points", "player-1", singleton("balance", 100L));
        store.delete("points", "player-1");
        assertFalse(store.load("points", "player-1").isPresent());
    }

    @Test
    void collectionsAreIsolatedFromEachOther() {
        store.save("points", "player-1", singleton("balance", 100L));
        store.save("cosmetics", "player-1", singleton("hat", "diamond_hat"));

        assertEquals(1, store.loadAll("points").size());
        assertEquals(1, store.loadAll("cosmetics").size());
        assertEquals("diamond_hat", store.loadAll("cosmetics").get(0).get("hat"));
    }

    @Test
    void roundTripsANestedMapValueLikeCosmeticSelections() {
        Map<String, Object> selections = new LinkedHashMap<>();
        selections.put("HAT", "diamond_hat");
        selections.put("PET", "wolf_pet");
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("selections", selections);

        store.save("cosmetics", "player-1", record);

        Optional<Map<String, Object>> loaded = store.load("cosmetics", "player-1");
        assertTrue(loaded.isPresent());
        Object rawSelections = loaded.get().get("selections");
        assertTrue(rawSelections instanceof Map, "nested value should decode back into a Map, not a "
                + (rawSelections == null ? "null" : rawSelections.getClass()));
        Map<?, ?> reloadedSelections = (Map<?, ?>) rawSelections;
        assertEquals("diamond_hat", reloadedSelections.get("HAT"));
        assertEquals("wolf_pet", reloadedSelections.get("PET"));

        List<Map<String, Object>> all = store.loadAll("cosmetics");
        assertEquals(1, all.size());
        assertTrue(all.get(0).get("selections") instanceof Map);
    }

    private static Map<String, Object> singleton(String key, Object value) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put(key, value);
        return record;
    }
}
