package dev.glacierlabs.glaciertabletop.runtime.storage;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class ServerIdentity {
    public static final String FIELD = "server";
    private static final String FILE = "server-id.txt";

    private ServerIdentity() {
    }

    public static synchronized String of(File dataFolder) {
        Path file = dataFolder.toPath().resolve(FILE);
        try {
            if (Files.exists(file)) {
                String known = Files.readString(file, StandardCharsets.UTF_8).trim();
                if (!known.isEmpty()) {
                    return known;
                }
            }
            String created = UUID.randomUUID().toString();
            Files.createDirectories(file.getParent());
            Files.writeString(file, created + "\n", StandardCharsets.UTF_8);
            return created;
        } catch (IOException failed) {
            throw new UncheckedIOException("Could not read " + file, failed);
        }
    }

    public static boolean owns(Object recorded, String server) {
        return recorded == null || server.equals(recorded.toString());
    }
}
