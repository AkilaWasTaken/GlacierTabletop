package dev.glacierlabs.glaciertabletop.runtime.storage;

import com.mongodb.MongoSocketException;
import com.mongodb.MongoTimeoutException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class WriteBehindDataStore implements DataStore, Executor, AutoCloseable {
    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MILLIS = 500L;
    private static final long LONGEST_DELAY_MILLIS = 5_000L;
    private static final long READ_WAIT_SECONDS = 30L;
    private static final long SHUTDOWN_WAIT_SECONDS = 5L;

    private final DataStore delegate;
    private final Logger logger;
    private final ExecutorService writer;
    private final Path file;
    private final Map<String, Write> unsaved = new LinkedHashMap<>();
    private volatile Thread writerThread;

    private record Write(String collection, String id, Map<String, Object> record) {
        String key() {
            return collection + "/" + id;
        }
    }

    public WriteBehindDataStore(DataStore delegate, Logger logger) {
        this(delegate, logger, null);
    }

    public WriteBehindDataStore(DataStore delegate, Logger logger, Path file) {
        this.file = file;
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "GlacierTabletop-Storage");
            thread.setDaemon(true);
            writerThread = thread;
            return thread;
        });
        if (file != null && Files.exists(file)) {
            replay();
        }
    }

    @Override
    public void save(String collection, String id, Map<String, Object> record) {
        Map<String, Object> copy = new LinkedHashMap<>(Objects.requireNonNull(record, "record"));
        write(new Write(collection, id, copy));
    }

    @Override
    public void delete(String collection, String id) {
        write(new Write(collection, id, null));
    }

    @Override
    public Optional<Map<String, Object>> load(String collection, String id) {
        awaitPendingWrites();
        return read("load " + collection + "/" + id, () -> delegate.load(collection, id));
    }

    @Override
    public List<Map<String, Object>> loadAll(String collection) {
        awaitPendingWrites();
        return new ArrayList<>(read("load " + collection, () -> delegate.loadAll(collection)));
    }

    @Override
    public boolean compareAndSet(String collection, String id, String expectedRevision, Map<String, Object> record) {
        if (onWriterThread()) {
            return delegate.compareAndSet(collection, id, expectedRevision, record);
        }
        Map<String, Object> copy = new LinkedHashMap<>(record);
        try {
            return writer.submit(() -> delegate.compareAndSet(collection, id, expectedRevision, copy)).get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while saving " + collection + "/" + id, interrupted);
        } catch (CancellationException cancelled) {
            throw new IllegalStateException("Storage closed before saving " + collection + "/" + id, cancelled);
        } catch (ExecutionException failure) {
            throw new IllegalStateException("Could not save " + collection + "/" + id, failure.getCause());
        }
    }

    @Override
    public boolean isShared() {
        return delegate.isShared();
    }

    @Override
    public void execute(Runnable work) {
        Objects.requireNonNull(work, "work");
        if (onWriterThread()) {
            work.run();
            return;
        }
        try {
            writer.execute(work);
        } catch (RejectedExecutionException shutDown) {
            work.run();
        }
    }

    public void awaitPendingWrites() {
        if (onWriterThread()) {
            return;
        }
        Future<?> marker;
        try {
            marker = writer.submit(() -> { });
        } catch (RejectedExecutionException shutDown) {
            return;
        }
        try {
            marker.get(READ_WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException exception) {
            logger.warning("[Storage] Still waiting on queued writes after " + READ_WAIT_SECONDS
                    + "s; reading anyway. Is the database reachable?");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (CancellationException | ExecutionException ignored) {
        }
    }

    @Override
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)) {
                int dropped = 1 + cancelPendingWork();
                writer.awaitTermination(LONGEST_DELAY_MILLIS, TimeUnit.MILLISECONDS);
                logger.severe("[Storage] Gave up waiting for the database after " + SHUTDOWN_WAIT_SECONDS
                        + "s with " + dropped + " job(s) left.");
            }
        } catch (InterruptedException exception) {
            cancelPendingWork();
            Thread.currentThread().interrupt();
        }
        keep();
    }

    private void keep() {
        synchronized (unsaved) {
            if (file == null || unsaved.isEmpty()) {
                return;
            }
            List<Map<String, Object>> writes = new ArrayList<>();
            for (Write write : unsaved.values()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("collection", write.collection());
                entry.put("id", write.id());
                if (write.record() != null) {
                    entry.put("record", write.record());
                }
                writes.add(entry);
            }
            try {
                Files.writeString(file, YamlDocumentCodec.encode(Map.of("writes", writes)));
                logger.warning("[Storage] Kept " + writes.size() + " change(s) in " + file.getFileName()
                        + ". They're saved on the next start.");
            } catch (IOException failed) {
                logger.log(Level.SEVERE, "[Storage] Could not write " + file + ".", failed);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void replay() {
        try {
            for (Object entry : (List<Object>) YamlDocumentCodec.decode(Files.readString(file)).get("writes")) {
                Map<String, Object> write = (Map<String, Object>) entry;
                write(new Write((String) write.get("collection"), (String) write.get("id"),
                        (Map<String, Object>) write.get("record")));
            }
        } catch (IOException | RuntimeException broken) {
            logger.log(Level.SEVERE, "[Storage] Could not read " + file + ".", broken);
            return;
        }
        execute(() -> {
            synchronized (unsaved) {
                if (!unsaved.isEmpty()) {
                    return;
                }
            }
            try {
                Files.deleteIfExists(file);
            } catch (IOException failed) {
                logger.log(Level.SEVERE, "[Storage] Could not delete " + file + ".", failed);
            }
        });
    }

    private int cancelPendingWork() {
        List<Runnable> pending = writer.shutdownNow();
        for (Runnable task : pending) {
            if (task instanceof Future<?>) {
                ((Future<?>) task).cancel(false);
            }
        }
        return pending.size();
    }

    private void write(Write write) {
        if (onWriterThread()) {
            writeNow(write);
            return;
        }
        synchronized (unsaved) {
            unsaved.remove(write.key());
            unsaved.put(write.key(), write);
        }
        execute(() -> {
            if (writeWithRetry(write)) {
                synchronized (unsaved) {
                    unsaved.remove(write.key(), write);
                }
            }
        });
    }

    private <T> T read(String description, Supplier<T> operation) {
        return onWriterThread() ? retrying(description, operation) : operation.get();
    }

    private boolean writeWithRetry(Write write) {
        try {
            writeNow(write);
            return true;
        } catch (StorageUnavailableException unavailable) {
            return false;
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "[Storage] Could not " + describe(write) + ".", exception);
            return !writer.isShutdown() && !unreachable(exception);
        }
    }

    private void writeNow(Write write) {
        retrying(describe(write), () -> {
            if (write.record() == null) {
                delegate.delete(write.collection(), write.id());
            } else {
                delegate.save(write.collection(), write.id(), write.record());
            }
            return null;
        });
    }

    private static String describe(Write write) {
        return (write.record() == null ? "delete " : "save ") + write.key();
    }

    private <T> T retrying(String description, Supplier<T> operation) {
        for (int attempt = 1; ; attempt++) {
            try {
                T result = operation.get();
                if (attempt > MAX_ATTEMPTS) {
                    logger.info("[Storage] The database is back.");
                }
                return result;
            } catch (StorageUnavailableException unavailable) {
                throw unavailable;
            } catch (RuntimeException exception) {
                if (attempt >= MAX_ATTEMPTS && !(onWriterThread() && unreachable(exception))) {
                    throw exception;
                }
                if (attempt == MAX_ATTEMPTS) {
                    logger.warning("[Storage] Could not " + description + " because the database can't be reached. "
                            + "Everything is kept in memory until it's back.");
                }
                try {
                    Thread.sleep(Math.min(LONGEST_DELAY_MILLIS, RETRY_DELAY_MILLIS * attempt));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw exception;
                }
            }
        }
    }

    private static boolean unreachable(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLTransientConnectionException || cause instanceof SQLNonTransientConnectionException
                    || cause instanceof SQLRecoverableException || cause instanceof MongoSocketException
                    || cause instanceof MongoTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private boolean onWriterThread() {
        return Thread.currentThread() == writerThread;
    }
}
