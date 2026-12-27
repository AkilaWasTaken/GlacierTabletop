package dev.glacierlabs.glaciertabletop.runtime.storage;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class MongoDataStore implements DataStore {
    private static final String ID_FIELD = "_id";

    private final MongoDatabase database;

    MongoDataStore(MongoDatabase database) {
        this.database = database;
    }

    @Override
    public void save(String collection, String id, Map<String, Object> record) {
        Document document = toDocument(record);
        document.put(ID_FIELD, id);
        database.getCollection(collection).replaceOne(
                Filters.eq(ID_FIELD, id), document, new ReplaceOptions().upsert(true)
        );
    }

    @Override
    public Optional<Map<String, Object>> load(String collection, String id) {
        Document document = database.getCollection(collection).find(Filters.eq(ID_FIELD, id)).first();
        if (document == null) {
            return Optional.empty();
        }
        document.remove(ID_FIELD);
        return Optional.of(document);
    }

    @Override
    public void delete(String collection, String id) {
        database.getCollection(collection).deleteOne(Filters.eq(ID_FIELD, id));
    }

    @Override
    public List<Map<String, Object>> loadAll(String collection) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Document document : database.getCollection(collection).find()) {
            document.remove(ID_FIELD);
            results.add(document);
        }
        return results;
    }

    @Override
    public boolean compareAndSet(String collection, String id, String expectedRevision, Map<String, Object> record) {
        Document replacement = toDocument(record);
        replacement.put(ID_FIELD, id);
        if (expectedRevision == null) {
            try {
                return database.getCollection(collection).insertOne(replacement).wasAcknowledged();
            } catch (MongoWriteException exception) {
                if (exception.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                    return false;
                }
                throw exception;
            }
        }
        return database.getCollection(collection).replaceOne(
                Filters.and(Filters.eq(ID_FIELD, id), Filters.eq(REVISION,
                        LEGACY_REVISION.equals(expectedRevision) ? null : expectedRevision)), replacement
        ).getMatchedCount() == 1L;
    }

    @Override
    public boolean isShared() {
        return true;
    }

    private static Document toDocument(Map<String, Object> record) {
        Document document = new Document();
        for (Map.Entry<String, Object> entry : record.entrySet()) {
            document.put(entry.getKey(), toBsonValue(entry.getValue()));
        }
        return document;
    }

    @SuppressWarnings("unchecked")
    private static Object toBsonValue(Object value) {
        if (value instanceof Map) {
            return toDocument((Map<String, Object>) value);
        }
        if (value instanceof List) {
            List<Object> converted = new ArrayList<>();
            for (Object element : (List<Object>) value) {
                converted.add(toBsonValue(element));
            }
            return converted;
        }
        return value;
    }
}
