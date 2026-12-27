package dev.glacierlabs.glaciertabletop.runtime.storage;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StorageConfigTest {
    @Test
    void mongoPoolAndTimeoutsFallBackToSaneDefaultsWhenUnset() {
        StorageConfig config = StorageConfig.load(new YamlConfiguration());

        assertEquals(20, config.mongoMaxPoolSize);
        assertEquals(0, config.mongoMinPoolSize);
        assertEquals(600_000L, config.mongoMaxIdleTimeMillis);
        assertEquals(10_000L, config.mongoConnectTimeoutMillis);
        assertEquals(30_000L, config.mongoSocketTimeoutMillis);
        assertEquals(10_000L, config.mongoServerSelectionTimeoutMillis);
    }

    @Test
    void mongoPoolAndTimeoutsReadConfiguredValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("backend", "mongodb");
        yaml.set("mongodb.pool.max-size", 50);
        yaml.set("mongodb.pool.min-size", 5);
        yaml.set("mongodb.pool.max-idle-time", "5m");
        yaml.set("mongodb.timeouts.connect", "3s");
        yaml.set("mongodb.timeouts.read", "15s");
        yaml.set("mongodb.timeouts.server-selection", "7s");

        StorageConfig config = StorageConfig.load(yaml);

        assertEquals(50, config.mongoMaxPoolSize);
        assertEquals(5, config.mongoMinPoolSize);
        assertEquals(300_000L, config.mongoMaxIdleTimeMillis);
        assertEquals(3_000L, config.mongoConnectTimeoutMillis);
        assertEquals(15_000L, config.mongoSocketTimeoutMillis);
        assertEquals(7_000L, config.mongoServerSelectionTimeoutMillis);
    }
}
