package dev.glacierlabs.glaciertabletop.runtime.bridge;

import org.bukkit.Bukkit;

public final class MainThreadGuard {
    private MainThreadGuard() {
    }

    public static void requirePrimaryThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("GlacierTabletop operations must run on the primary server thread.");
        }
    }
}
