package dev.glacierlabs.glaciertabletop.testsupport;

import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class RecordingDataStore implements DataStore {
    private final DataStore delegate;
    private final Map<String, AtomicInteger> saveCounts = new ConcurrentHashMap<>();

    public RecordingDataStore(DataStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void save(String collection, String id, Map<String, Object> record) {
        saveCounts.computeIfAbsent(collection, key -> new AtomicInteger()).incrementAndGet();
        delegate.save(collection, id, record);
    }

    @Override
    public Optional<Map<String, Object>> load(String collection, String id) {
        return delegate.load(collection, id);
    }

    @Override
    public void delete(String collection, String id) {
        delegate.delete(collection, id);
    }

    @Override
    public List<Map<String, Object>> loadAll(String collection) {
        return delegate.loadAll(collection);
    }

    public int saveCount(String collection) {
        AtomicInteger counter = saveCounts.get(collection);
        return counter == null ? 0 : counter.get();
    }
}
