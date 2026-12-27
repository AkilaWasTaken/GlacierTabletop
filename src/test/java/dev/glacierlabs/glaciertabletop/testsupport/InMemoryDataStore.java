package dev.glacierlabs.glaciertabletop.testsupport;

import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryDataStore implements DataStore {
    private final Map<String, Map<String, Map<String, Object>>> collections = new LinkedHashMap<>();

    @Override
    public synchronized void save(String collection, String id, Map<String, Object> record) {
        collections.computeIfAbsent(collection, key -> new LinkedHashMap<>())
                .put(id, new LinkedHashMap<>(record));
    }

    @Override
    public synchronized Optional<Map<String, Object>> load(String collection, String id) {
        Map<String, Map<String, Object>> records = collections.get(collection);
        if (records == null || !records.containsKey(id)) {
            return Optional.empty();
        }
        return Optional.of(new LinkedHashMap<>(records.get(id)));
    }

    @Override
    public synchronized void delete(String collection, String id) {
        Map<String, Map<String, Object>> records = collections.get(collection);
        if (records != null) {
            records.remove(id);
        }
    }

    @Override
    public synchronized List<Map<String, Object>> loadAll(String collection) {
        Map<String, Map<String, Object>> records = collections.get(collection);
        List<Map<String, Object>> result = new ArrayList<>();
        if (records != null) {
            for (Map<String, Object> record : records.values()) {
                result.add(new LinkedHashMap<>(record));
            }
        }
        return result;
    }

    public synchronized int size(String collection) {
        Map<String, Map<String, Object>> records = collections.get(collection);
        return records == null ? 0 : records.size();
    }
}
