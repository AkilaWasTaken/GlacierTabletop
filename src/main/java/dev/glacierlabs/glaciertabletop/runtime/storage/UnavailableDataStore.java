package dev.glacierlabs.glaciertabletop.runtime.storage;

import java.util.List;
import java.util.Map;
import java.util.Optional;

final class UnavailableDataStore implements DataStore {
    private final String reason;

    UnavailableDataStore(String reason) {
        this.reason = reason;
    }

    @Override
    public void save(String collection, String id, Map<String, Object> record) {
        throw new StorageUnavailableException(reason);
    }

    @Override
    public Optional<Map<String, Object>> load(String collection, String id) {
        throw new StorageUnavailableException(reason);
    }

    @Override
    public void delete(String collection, String id) {
        throw new StorageUnavailableException(reason);
    }

    @Override
    public List<Map<String, Object>> loadAll(String collection) {
        throw new StorageUnavailableException(reason);
    }
}
