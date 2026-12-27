package dev.glacierlabs.glaciertabletop.runtime.modules.stats;

import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.testsupport.InMemoryDataStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedStatsTest {
    @Test
    void aResultIsAddedToWhatAnotherServerStored() {
        DataStore store = new InMemoryDataStore();
        store.save(StatsModule.COLLECTION, "id", Map.of("id", "id", "name", "Old", "wins", 5, "losses", 2, "draws", 1,
                "rating", 1080, "streak", 3, "best", 3));
        StatsModule.addToStored(store, result("one", "here", 16, 1), 1000);
        Map<String, Object> row = store.load(StatsModule.COLLECTION, "id").orElseThrow();
        assertEquals("New", row.get("name"));
        assertEquals(6, row.get("wins"));
        assertEquals(2, row.get("losses"));
        assertEquals(1096, row.get("rating"));
        assertEquals(4, row.get("streak"));
        assertEquals(4, row.get("best"));
    }

    @Test
    void aFirstResultStartsFromTheStartRating() {
        DataStore store = new InMemoryDataStore();
        assertEquals(984, StatsModule.addToStored(store, result("one", "here", -16, 0), 1000).rating);
        assertEquals(1, store.load(StatsModule.COLLECTION, "id").orElseThrow().get("losses"));
    }

    @Test
    void resultsLeftByThisServerAreAddedOnceOnTheNextStart() {
        DataStore store = new InMemoryDataStore();
        store.save(StatsModule.RESULTS, "bad", Map.of("id", "bad", ServerIdentity.FIELD, "here"));
        store.save(StatsModule.RESULTS, "one", result("one", "here", 16, 1));
        store.save(StatsModule.RESULTS, "two", result("two", "here", 14, 1));
        store.save(StatsModule.RESULTS, "other", result("other", "elsewhere", 12, 1));
        for (int start = 0; start < 2; start++) {
            StatsModule.addUnfinished(store, "here", 1000, Logger.getAnonymousLogger());
        }
        Map<String, Object> row = store.load(StatsModule.COLLECTION, "id").orElseThrow();
        assertEquals(2, row.get("wins"));
        assertEquals(1030, row.get("rating"));
        assertTrue(store.load(StatsModule.RESULTS, "one").isEmpty());
        assertTrue(store.load(StatsModule.RESULTS, "other").isPresent());
    }

    private static Map<String, Object> result(String key, String server, int change, double score) {
        return Map.of("id", key, "row", "id", "name", "New", "change", change, "score", score, ServerIdentity.FIELD, server);
    }
}
