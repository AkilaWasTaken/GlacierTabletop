package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import java.util.UUID;

public interface StakeProvider {
    String name();

    boolean available();

    boolean take(UUID player, long amount);

    void give(UUID player, long amount);

    String format(long amount);

    static IllegalStateException refused(UUID player, long amount, Throwable cause) {
        return new IllegalStateException("The currency plugin refused " + amount + " for " + player + ".", cause);
    }
}
