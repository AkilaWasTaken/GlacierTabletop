package dev.glacierlabs.glaciertabletop.runtime.storage;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MysqlUrlTest {
    @Test
    void urlCarriesPlainQueryParameters() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("mysql.host", "db.example");
        yaml.set("mysql.port", 3307);
        yaml.set("mysql.database", "shards");
        yaml.set("mysql.use-ssl", true);

        assertEquals("jdbc:mysql://db.example:3307/shards?useSSL=true&allowPublicKeyRetrieval=true"
                        + "&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8",
                StorageEngine.buildMysqlUrl(StorageConfig.load(yaml)));
    }
}
