package dev.glacierlabs.glaciertabletop.runtime.storage;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class SqlDataStore implements DataStore {
    private static final String TABLE = "glaciertabletop_storage";

    private final DataSource pool;
    private final StorageBackend backend;

    SqlDataStore(DataSource pool, StorageBackend backend) {
        this.pool = pool;
        this.backend = backend;
    }

    @Override
    public boolean isShared() {
        return backend != StorageBackend.SQLITE;
    }

    void createSchema() {
        String ddl = backend == StorageBackend.MYSQL
                ? "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                        + "collection VARCHAR(64) NOT NULL, "
                        + "id VARCHAR(191) NOT NULL, "
                        + "data LONGTEXT NOT NULL, "
                        + "PRIMARY KEY (collection, id)) CHARACTER SET utf8mb4"
                : "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                        + "collection TEXT NOT NULL, "
                        + "id TEXT NOT NULL, "
                        + "data TEXT NOT NULL, "
                        + "PRIMARY KEY (collection, id))";
        try (Connection connection = pool.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(ddl);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not create the storage table", exception);
        }
    }

    @Override
    public void save(String collection, String id, Map<String, Object> record) {
        requireIdentifier(collection, "collection");
        requireIdentifier(id, "id");
        String data = YamlDocumentCodec.encode(record);
        String sql = backend == StorageBackend.MYSQL
                ? "INSERT INTO " + TABLE + " (collection, id, data) VALUES (?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE data = VALUES(data)"
                : "INSERT INTO " + TABLE + " (collection, id, data) VALUES (?, ?, ?) "
                        + "ON CONFLICT(collection, id) DO UPDATE SET data = excluded.data";
        try (Connection connection = pool.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, collection);
            statement.setString(2, id);
            statement.setString(3, data);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not save " + collection + "/" + id, exception);
        }
    }

    @Override
    public Optional<Map<String, Object>> load(String collection, String id) {
        requireIdentifier(collection, "collection");
        requireIdentifier(id, "id");
        String sql = "SELECT data FROM " + TABLE + " WHERE collection = ? AND id = ?";
        try (Connection connection = pool.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, collection);
            statement.setString(2, id);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return Optional.empty();
                }
                return Optional.of(YamlDocumentCodec.decode(results.getString("data")));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not load " + collection + "/" + id, exception);
        }
    }

    @Override
    public void delete(String collection, String id) {
        requireIdentifier(collection, "collection");
        requireIdentifier(id, "id");
        String sql = "DELETE FROM " + TABLE + " WHERE collection = ? AND id = ?";
        try (Connection connection = pool.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, collection);
            statement.setString(2, id);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not delete " + collection + "/" + id, exception);
        }
    }

    @Override
    public List<Map<String, Object>> loadAll(String collection) {
        requireIdentifier(collection, "collection");
        String sql = "SELECT data FROM " + TABLE + " WHERE collection = ?";
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection connection = pool.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, collection);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    results.add(YamlDocumentCodec.decode(resultSet.getString("data")));
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not load collection " + collection, exception);
        }
        return results;
    }

    @Override
    public boolean compareAndSet(String collection, String id, String expectedRevision, Map<String, Object> record) {
        requireIdentifier(collection, "collection");
        requireIdentifier(id, "id");
        String data = YamlDocumentCodec.encode(record);
        try (Connection connection = pool.getConnection()) {
            if (expectedRevision == null) {
                String insert = backend == StorageBackend.MYSQL
                        ? "INSERT IGNORE INTO " + TABLE + " (collection, id, data) VALUES (?, ?, ?)"
                        : "INSERT INTO " + TABLE + " (collection, id, data) VALUES (?, ?, ?) "
                        + "ON CONFLICT(collection, id) DO NOTHING";
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, collection);
                    statement.setString(2, id);
                    statement.setString(3, data);
                    return statement.executeUpdate() == 1;
                }
            }

            String current;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT data FROM " + TABLE + " WHERE collection = ? AND id = ?")) {
                statement.setString(1, collection);
                statement.setString(2, id);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return false;
                    }
                    current = result.getString("data");
                }
            }
            Object actualRevision = YamlDocumentCodec.decode(current).get(REVISION);
            if (LEGACY_REVISION.equals(expectedRevision) ? actualRevision != null : !expectedRevision.equals(actualRevision)) {
                return false;
            }
            String comparison = backend == StorageBackend.MYSQL ? "BINARY data = BINARY ?" : "data = ?";
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE " + TABLE + " SET data = ? WHERE collection = ? AND id = ? AND " + comparison)) {
                statement.setString(1, data);
                statement.setString(2, collection);
                statement.setString(3, id);
                statement.setString(4, current);
                return statement.executeUpdate() == 1;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not update revision of " + collection + "/" + id, exception);
        }
    }

    private static void requireIdentifier(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
