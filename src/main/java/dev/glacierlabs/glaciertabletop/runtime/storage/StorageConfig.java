package dev.glacierlabs.glaciertabletop.runtime.storage;

import dev.glacierlabs.glaciertabletop.runtime.util.DurationParser;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;

final class StorageConfig {
    final StorageBackend backend;

    final String sqliteFile;

    final String mysqlHost;
    final int mysqlPort;
    final String mysqlDatabase;
    final String mysqlUsername;
    final String mysqlPassword;
    final boolean mysqlUseSsl;
    final int mysqlPoolSize;

    final String mongoConnectionUri;
    final String mongoHost;
    final int mongoPort;
    final String mongoDatabase;
    final String mongoUsername;
    final String mongoPassword;
    final String mongoAuthDatabase;
    final int mongoMaxPoolSize;
    final int mongoMinPoolSize;
    final long mongoMaxIdleTimeMillis;
    final long mongoConnectTimeoutMillis;
    final long mongoSocketTimeoutMillis;
    final long mongoServerSelectionTimeoutMillis;

    private StorageConfig(FileConfiguration config) {
        backend = parseBackend(config.getString("backend", "sqlite"));
        sqliteFile = config.getString("sqlite.file", "storage.db");
        mysqlHost = config.getString("mysql.host", "localhost");
        mysqlPort = config.getInt("mysql.port", 3306);
        mysqlDatabase = config.getString("mysql.database", "glaciertabletop");
        mysqlUsername = config.getString("mysql.username", "root");
        mysqlPassword = config.getString("mysql.password", "");
        mysqlUseSsl = config.getBoolean("mysql.use-ssl", false);
        mysqlPoolSize = Math.max(1, config.getInt("mysql.pool-size", 6));
        mongoConnectionUri = config.getString("mongodb.connection-uri", "");
        mongoHost = config.getString("mongodb.host", "localhost");
        mongoPort = config.getInt("mongodb.port", 27017);
        mongoDatabase = config.getString("mongodb.database", "glaciertabletop");
        mongoUsername = config.getString("mongodb.username", "");
        mongoPassword = config.getString("mongodb.password", "");
        mongoAuthDatabase = config.getString("mongodb.auth-database", "admin");
        mongoMaxPoolSize = Math.max(1, config.getInt("mongodb.pool.max-size", 20));
        mongoMinPoolSize = Math.max(0, config.getInt("mongodb.pool.min-size", 0));
        mongoMaxIdleTimeMillis = duration(config, "mongodb.pool.max-idle-time", "10m");
        mongoConnectTimeoutMillis = duration(config, "mongodb.timeouts.connect", "10s");
        mongoSocketTimeoutMillis = duration(config, "mongodb.timeouts.read", "30s");
        mongoServerSelectionTimeoutMillis = duration(config, "mongodb.timeouts.server-selection", "10s");
    }

    static StorageConfig load(FileConfiguration config) {
        return new StorageConfig(config);
    }

    private static StorageBackend parseBackend(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "mysql":
                return StorageBackend.MYSQL;
            case "mongodb":
            case "mongo":
                return StorageBackend.MONGODB;
            case "sqlite":
            case "":
                return StorageBackend.SQLITE;
            default:
                throw new IllegalStateException(
                        "storage.yml: unknown backend '" + value + "'; expected sqlite, mysql, or mongodb"
                );
        }
    }

    private static long duration(FileConfiguration config, String path, String fallback) {
        return DurationParser.parseMilliseconds(config.getString(path, fallback))
                .orElse(DurationParser.milliseconds(fallback));
    }
}
