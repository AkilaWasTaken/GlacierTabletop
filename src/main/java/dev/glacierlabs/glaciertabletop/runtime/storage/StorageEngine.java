package dev.glacierlabs.glaciertabletop.runtime.storage;

import com.mongodb.MongoClientSettings;
import com.mongodb.MongoCredential;
import com.mongodb.ServerAddress;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.glacierlabs.glaciertabletop.runtime.config.YamlFile;
import org.bson.Document;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class StorageEngine implements AutoCloseable {
    private static final long STARTUP_WAIT_MILLIS = 30_000L;
    private final DataStore rawStore;
    private final AutoCloseable resource;
    private final StorageBackend backend;
    private WriteBehindDataStore store;
    private boolean available = true;

    private StorageEngine(DataStore rawStore, AutoCloseable resource, StorageBackend backend) {
        this.rawStore = rawStore;
        this.resource = resource;
        this.backend = backend;
    }

    public static StorageEngine start(JavaPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        StorageBackend configuredBackend = null;
        StorageEngine engine;
        try {
            YamlFile file = new YamlFile(plugin, "storage.yml");
            StorageConfig config = StorageConfig.load(file.get());
            configuredBackend = config.backend;
            engine = open(plugin, config);
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not start storage from storage.yml. Modules that "
                    + "require storage may be unavailable until the configuration or database is fixed "
                    + "and the server is restarted.", exception);
            String reason = exception.getMessage() == null ? "Storage startup failed" : exception.getMessage();
            engine = new StorageEngine(new UnavailableDataStore(reason), () -> { }, configuredBackend);
            engine.available = false;
        }
        engine.store = new WriteBehindDataStore(engine.rawStore, plugin.getLogger(),
                plugin.getDataFolder().toPath().resolve("unsaved.yml"));
        return engine;
    }

    public boolean isAvailable() {
        return available;
    }

    private static StorageEngine open(JavaPlugin plugin, StorageConfig config) {
        try {
            switch (config.backend) {
                case MYSQL:
                    return startSql(buildMysqlUrl(config), config.mysqlUsername, config.mysqlPassword,
                            config.mysqlPoolSize, StorageBackend.MYSQL, com.mysql.cj.jdbc.Driver.class);
                case MONGODB:
                    return startMongo(config);
                case SQLITE:
                default:
                    return startSql(buildSqliteUrl(plugin, config), "", "",
                            1, StorageBackend.SQLITE, org.sqlite.JDBC.class);
            }
        } catch (SQLException | RuntimeException | LinkageError exception) {
            throw new IllegalStateException(
                    "Could not start the " + config.backend + " storage backend; check storage.yml", exception
            );
        }
    }

    public WriteBehindDataStore store() {
        return store;
    }

    public StorageBackend backend() {
        return backend;
    }

    @Override
    public void close() {
        if (store != null) {
            store.close();
        }
        try {
            resource.close();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not close the " + backend + " storage backend", exception);
        }
    }

    private static StorageEngine startSql(String jdbcUrl, String username, String password, int poolSize,
                                          StorageBackend backend, Class<? extends Driver> driverClass)
            throws SQLException {
        try {
            Class.forName(driverClass.getName());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "JDBC driver " + driverClass.getName() + " is missing from the plugin jar", exception
            );
        }
        HikariDataSource pool = buildDataSource(jdbcUrl, username, password, poolSize, backend);
        SqlDataStore store = new SqlDataStore(pool, backend);
        try {
            store.createSchema();
        } catch (RuntimeException exception) {
            pool.close();
            throw exception;
        }
        return new StorageEngine(store, pool, backend);
    }

    private static HikariDataSource buildDataSource(String jdbcUrl, String username, String password,
                                                     int poolSize, StorageBackend backend) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(jdbcUrl);
        if (username != null && !username.isEmpty()) {
            hikariConfig.setUsername(username);
            hikariConfig.setPassword(password);
        }
        hikariConfig.setPoolName("GlacierTabletop-" + backend);
        hikariConfig.setMaximumPoolSize(poolSize);
        hikariConfig.setMinimumIdle(Math.min(poolSize, backend == StorageBackend.SQLITE ? 1 : 2));
        hikariConfig.setConnectionTimeout(10_000L);
        hikariConfig.setIdleTimeout(600_000L);
        hikariConfig.setMaxLifetime(1_800_000L);
        hikariConfig.setLeakDetectionThreshold(60_000L);
        hikariConfig.setAutoCommit(true);
        if (backend == StorageBackend.MYSQL) {
            hikariConfig.setInitializationFailTimeout(STARTUP_WAIT_MILLIS);
            hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
            hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
            hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
            hikariConfig.addDataSourceProperty("useServerPrepStmts", "true");
        }
        return new HikariDataSource(hikariConfig);
    }

    private static StorageEngine startMongo(StorageConfig config) {
        MongoClient client = config.mongoConnectionUri.trim().isEmpty()
                ? MongoClients.create(buildMongoSettings(config))
                : MongoClients.create(config.mongoConnectionUri.trim());
        try {
            MongoDatabase database = client.getDatabase(config.mongoDatabase);
            database.runCommand(new Document("ping", 1));
            return new StorageEngine(new MongoDataStore(database), client, StorageBackend.MONGODB);
        } catch (RuntimeException | LinkageError exception) {
            client.close();
            throw new IllegalStateException("Could not open the configured MongoDB database", exception);
        }
    }

    private static MongoClientSettings buildMongoSettings(StorageConfig config) {
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
                .applyToClusterSettings(settings -> settings
                        .hosts(Collections.singletonList(new ServerAddress(config.mongoHost, config.mongoPort)))
                        .serverSelectionTimeout(config.mongoServerSelectionTimeoutMillis, TimeUnit.MILLISECONDS))
                .applyToConnectionPoolSettings(settings -> settings
                        .maxSize(config.mongoMaxPoolSize)
                        .minSize(config.mongoMinPoolSize)
                        .maxConnectionIdleTime(config.mongoMaxIdleTimeMillis, TimeUnit.MILLISECONDS))
                .applyToSocketSettings(settings -> settings
                        .connectTimeout((int) config.mongoConnectTimeoutMillis, TimeUnit.MILLISECONDS)
                        .readTimeout((int) config.mongoSocketTimeoutMillis, TimeUnit.MILLISECONDS))
                .retryWrites(true)
                .retryReads(true)
                .applicationName("GlacierTabletop");
        if (!config.mongoUsername.isEmpty()) {
            builder.credential(MongoCredential.createCredential(
                    config.mongoUsername, config.mongoAuthDatabase, config.mongoPassword.toCharArray()
            ));
        }
        return builder.build();
    }

    static String buildMysqlUrl(StorageConfig config) {
        return "jdbc:mysql://" + config.mysqlHost + ":" + config.mysqlPort + "/" + config.mysqlDatabase
                + "?useSSL=" + config.mysqlUseSsl
                + "&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8";
    }

    private static String buildSqliteUrl(JavaPlugin plugin, StorageConfig config) {
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            throw new IllegalStateException("Could not create " + dataFolder.getPath());
        }
        File databaseFile = new File(dataFolder, config.sqliteFile);
        File parent = databaseFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IllegalStateException("Could not create " + parent.getPath());
        }
        return "jdbc:sqlite:" + databaseFile.getAbsolutePath();
    }
}
