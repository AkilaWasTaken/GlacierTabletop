package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import dev.glacierlabs.glaciertabletop.testsupport.BukkitTestServer;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShardsStakesTest {
    public enum Cause {
        PLUGIN
    }

    public interface Wallet {
        boolean deposit(UUID player, long amount, Cause cause, String detail);
    }

    public record Shards(Wallet wallet) {
        public Optional<Wallet> getWalletApi() {
            return Optional.of(wallet);
        }
    }

    private static ShardsStakes stakes(Wallet wallet) throws ReflectiveOperationException {
        BukkitTestServer.install();
        return new ShardsStakes(new Shards(wallet), Shards.class.getMethod("getWalletApi"), Wallet.class, Cause.PLUGIN);
    }

    @Test
    void aDepositThatFailsIsReported() throws ReflectiveOperationException {
        UUID player = UUID.randomUUID();
        assertDoesNotThrow(() -> stakes((who, amount, cause, detail) -> true).give(player, 5));
        ShardsStakes full = stakes((who, amount, cause, detail) -> false);
        assertThrows(IllegalStateException.class, () -> full.give(player, 5));
        ShardsStakes wrongThread = stakes((who, amount, cause, detail) -> {
            throw new IllegalStateException("must run on the primary server thread");
        });
        assertThrows(IllegalStateException.class, () -> wrongThread.give(player, 5));
    }
}
