package dev.glacierlabs.glaciertabletop.runtime.storage;

import dev.glacierlabs.glaciertabletop.testsupport.InMemoryDataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WriteBehindDataStoreTest {
    private static final Logger LOGGER = Logger.getLogger("WriteBehindDataStoreTest");

    @Test
    void laterWritesToTheSameRecordWin() {
        InMemoryDataStore backing = new InMemoryDataStore();
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        for (int value = 0; value < 500; value++) {
            store.save("points", "alice", Collections.singletonMap("balance", value));
        }
        assertEquals(499, store.load("points", "alice").get().get("balance"));
        store.close();
    }

    @Test
    void readsWaitForQueuedWrites() throws InterruptedException {
        InMemoryDataStore backing = new InMemoryDataStore();
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        CountDownLatch release = new CountDownLatch(1);
        store.execute(() -> {
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });
        store.save("friends", "bob", Collections.singletonMap("friends", "alice"));
        assertEquals(0, backing.size("friends"), "the save should still be queued");

        release.countDown();
        List<Map<String, Object>> all = store.loadAll("friends");
        assertEquals(1, all.size());
        store.close();
    }

    @Test
    void retriesAFailedWrite() {
        AtomicInteger attempts = new AtomicInteger();
        InMemoryDataStore backing = new InMemoryDataStore();
        DataStore flaky = new DataStore() {
            @Override
            public void save(String collection, String id, Map<String, Object> record) {
                if (attempts.incrementAndGet() < 2) {
                    throw new IllegalStateException("connection reset");
                }
                backing.save(collection, id, record);
            }

            @Override
            public Optional<Map<String, Object>> load(String collection, String id) {
                return backing.load(collection, id);
            }

            @Override
            public void delete(String collection, String id) {
                backing.delete(collection, id);
            }

            @Override
            public List<Map<String, Object>> loadAll(String collection) {
                return backing.loadAll(collection);
            }
        };
        WriteBehindDataStore store = new WriteBehindDataStore(flaky, LOGGER);
        store.save("shop", "alice:kit", Collections.singletonMap("entry", "kit"));
        assertTrue(store.load("shop", "alice:kit").isPresent());
        assertEquals(2, attempts.get());
        store.close();
    }

    @Test
    void waitsForADatabaseThatIsAwayButNotForABrokenRecord() {
        AtomicInteger attempts = new AtomicInteger();
        InMemoryDataStore backing = new InMemoryDataStore() {
            @Override
            public void save(String collection, String id, Map<String, Object> record) {
                if (id.equals("broken")) {
                    throw new IllegalStateException("bad record");
                }
                super.save(collection, id, record);
            }

            @Override
            public Optional<Map<String, Object>> load(String collection, String id) {
                if (attempts.incrementAndGet() <= 3) {
                    throw new IllegalStateException(new SQLTransientConnectionException("no connection"));
                }
                return super.load(collection, id);
            }
        };
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        store.save("stats", "broken", Map.of("wins", 1));
        store.execute(() -> store.save("stats", "alice", Map.of("wins", store.load("stats", "alice").isPresent() ? 2 : 1)));
        store.close();
        assertEquals(4, attempts.get());
        assertEquals(1, backing.load("stats", "alice").orElseThrow().get("wins"));
        assertFalse(backing.load("stats", "broken").isPresent());
    }

    @Test
    void changesThatCouldNotBeSavedAreSavedOnTheNextStart(@TempDir Path folder) {
        Path file = folder.resolve("unsaved.yml");
        InMemoryDataStore backing = new InMemoryDataStore();
        backing.save("escrow", "paid", Map.of("each", 100));
        WriteBehindDataStore away = new WriteBehindDataStore(new UnavailableDataStore("away"), LOGGER, file);
        away.save("escrow", "paid", Map.of("each", 200));
        away.delete("escrow", "paid");
        away.save("escrow", "owed", Map.of("each", 50, "taken", List.of("alice")));
        away.close();
        new WriteBehindDataStore(new UnavailableDataStore("still away"), LOGGER, file).close();

        WriteBehindDataStore back = new WriteBehindDataStore(backing, LOGGER, file);
        assertFalse(back.load("escrow", "paid").isPresent());
        assertEquals(Map.of("each", 50, "taken", List.of("alice")), back.load("escrow", "owed").orElseThrow());
        back.close();
        assertFalse(Files.exists(file));
    }

    @Test
    void anOutageAtShutdownKeepsTheWriteInProgress(@TempDir Path folder) {
        Path file = folder.resolve("unsaved.yml");
        WriteBehindDataStore store = new WriteBehindDataStore(new InMemoryDataStore() {
            @Override
            public void delete(String collection, String id) {
                throw new IllegalStateException(new SQLException("Interrupted during connection acquisition"));
            }
        }, LOGGER, file);
        store.delete("escrow", "paid");
        Thread.currentThread().interrupt();
        store.close();
        assertTrue(Thread.interrupted());
        assertTrue(Files.exists(file));
    }

    @Test
    void closeFinishesQueuedWrites() {
        InMemoryDataStore backing = new InMemoryDataStore();
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        for (int i = 0; i < 100; i++) {
            store.save("votes", "player-" + i, Collections.singletonMap("votes", i));
        }
        store.close();
        assertEquals(100, backing.size("votes"));
    }

    @Test
    void abortedShutdownReleasesQueuedRevisionWriter() throws Exception {
        InMemoryDataStore backing = new InMemoryDataStore();
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        CountDownLatch workerStarted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        store.execute(() -> {
            workerStarted.countDown();
            try {
                release.await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        });
        FutureTask<Boolean> result = new FutureTask<>(() -> store.compareAndSet(
                "inventory", "job", null, Collections.singletonMap(DataStore.REVISION, "next")));
        Thread requester = new Thread(result);
        requester.setDaemon(true);
        try {
            assertTrue(workerStarted.await(5, TimeUnit.SECONDS));
            requester.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (requester.getState() != Thread.State.WAITING && System.nanoTime() < deadline) {
                Thread.sleep(1);
            }
            assertEquals(Thread.State.WAITING, requester.getState());

            Thread.currentThread().interrupt();
            store.close();
            assertTrue(Thread.interrupted());

            ExecutionException cancelled = assertThrows(ExecutionException.class,
                    () -> result.get(1, TimeUnit.SECONDS));
            assertTrue(cancelled.getCause() instanceof IllegalStateException);
            assertFalse(backing.load("inventory", "job").isPresent());
        } finally {
            requester.interrupt();
            release.countDown();
            store.close();
        }
    }

    @Test
    void writesAfterCloseStillReachTheStore() {
        InMemoryDataStore backing = new InMemoryDataStore();
        WriteBehindDataStore store = new WriteBehindDataStore(backing, LOGGER);
        store.close();
        store.delete("maintenance_state", "state");
        store.save("maintenance_state", "state", Collections.singletonMap("enabled", true));
        assertFalse(backing.loadAll("maintenance_state").isEmpty());
    }
}
