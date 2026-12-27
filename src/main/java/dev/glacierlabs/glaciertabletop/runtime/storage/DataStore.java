package dev.glacierlabs.glaciertabletop.runtime.storage;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface DataStore {
    String REVISION = "revision";
    String LEGACY_REVISION = "";

    void save(String collection, String id, Map<String, Object> record);

    Optional<Map<String, Object>> load(String collection, String id);

    void delete(String collection, String id);

    List<Map<String, Object>> loadAll(String collection);

    default boolean isShared() {
        return false;
    }

    default boolean compareAndSet(String collection, String id, String expectedRevision, Map<String, Object> record) {
        synchronized (this) {
            Optional<Map<String, Object>> current = load(collection, id);
            Object actualRevision = current.isPresent() ? current.get().get(REVISION) : null;
            boolean matches = expectedRevision == null ? !current.isPresent()
                    : current.isPresent() && (LEGACY_REVISION.equals(expectedRevision)
                            ? actualRevision == null : expectedRevision.equals(actualRevision));
            if (!matches) {
                return false;
            }
            save(collection, id, record);
            return true;
        }
    }
}
