package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.testsupport.InMemoryDataStore;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EscrowTest {
    static final UUID A = UUID.randomUUID();
    static final UUID B = UUID.randomUUID();

    static final class Wallets implements StakeProvider {
        final Map<UUID, Long> balance = new HashMap<>();
        UUID refuses;
        UUID crashesFor;

        Wallets(long a, long b) {
            balance.put(A, a);
            balance.put(B, b);
        }

        @Override
        public String name() {
            return "test";
        }

        @Override
        public boolean available() {
            return true;
        }

        boolean has(UUID player, long amount) {
            return balance.getOrDefault(player, 0L) >= amount;
        }

        @Override
        public boolean take(UUID player, long amount) {
            if (player.equals(crashesFor)) {
                throw new IllegalStateException("economy crashed");
            }
            if (!has(player, amount)) {
                return false;
            }
            balance.merge(player, -amount, Long::sum);
            return true;
        }

        @Override
        public void give(UUID player, long amount) {
            if (player.equals(refuses)) {
                throw new IllegalStateException("refused");
            }
            balance.merge(player, amount, Long::sum);
        }

        @Override
        public String format(long amount) {
            return "$" + amount;
        }
    }

    final InMemoryDataStore store = new InMemoryDataStore();

    static int recover(Escrow escrow) {
        return escrow.refund(escrow.claimUnfinished());
    }

    @Test
    void holdTakesEverySeat() {
        Wallets wallets = new Wallets(500, 500);
        assertTrue(new Escrow(store, wallets, "here").hold("m", List.of(A, B), 100).isEmpty());
        assertEquals(400, wallets.balance.get(A));
        assertEquals(400, wallets.balance.get(B));
    }

    @Test
    void partialChargeRollsBack() {
        Wallets wallets = new Wallets(500, 50);
        Optional<UUID> short_ = new Escrow(store, wallets, "here").hold("m", List.of(A, B), 100);
        assertEquals(Optional.of(B), short_);
        assertEquals(500, wallets.balance.get(A));
        assertEquals(50, wallets.balance.get(B));
        assertEquals(0, recover(new Escrow(store, wallets, "here")));
    }

    @Test
    void crashingCurrencyGivesTheFirstStakeBack() {
        Wallets wallets = new Wallets(500, 500);
        wallets.crashesFor = B;
        assertEquals(Optional.of(B), new Escrow(store, wallets, "here").hold("m", List.of(A, B), 100));
        assertEquals(500, wallets.balance.get(A));
    }

    @Test
    void winnerGetsPotMinusFee() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        assertEquals(190, escrow.payWinner("m", A, 5));
        assertEquals(590, wallets.balance.get(A));
        assertEquals(400, wallets.balance.get(B));
    }

    @Test
    void drawRefundsAll() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        escrow.refund("m");
        assertEquals(500, wallets.balance.get(A));
        assertEquals(500, wallets.balance.get(B));
    }

    @Test
    void payWinnerTwiceOnlyPaysOnce() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        escrow.payWinner("m", A, 0);
        escrow.payWinner("m", A, 0);
        escrow.refund("m");
        assertEquals(600, wallets.balance.get(A));
        assertEquals(400, wallets.balance.get(B));
    }

    @Test
    void recoverRefundsOnceAcrossRestarts() {
        Wallets wallets = new Wallets(500, 500);
        new Escrow(store, wallets, "here").hold("m", List.of(A, B), 100);
        assertEquals(1, recover(new Escrow(store, wallets, "here")));
        assertEquals(0, recover(new Escrow(store, wallets, "here")));
        assertEquals(500, wallets.balance.get(A));
        assertEquals(500, wallets.balance.get(B));
    }

    @Test
    void recoverRefundsOnlyTakenSeats() {
        Wallets wallets = new Wallets(500, 500);
        Map<String, Object> half = new HashMap<>();
        half.put("id", "m");
        half.put("seats", List.of(A.toString(), B.toString()));
        half.put("each", 100L);
        half.put("taken", List.of(A.toString()));
        half.put("revision", "1");
        wallets.balance.put(A, 400L);
        store.save(Escrow.COLLECTION, "m", half);
        assertEquals(1, recover(new Escrow(store, wallets, "here")));
        assertEquals(500, wallets.balance.get(A));
        assertEquals(500, wallets.balance.get(B));
    }

    @Test
    void refundThatFailsIsTriedAgainForThatPlayerOnly() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        wallets.refuses = A;
        assertEquals(List.of(B), escrow.refund("m"));
        wallets.refuses = null;
        assertEquals(1, recover(new Escrow(store, wallets, "here")));
        assertEquals(500, wallets.balance.get(A));
        assertEquals(500, wallets.balance.get(B));
    }

    @Test
    void prizeThatCannotBePaidIsReturnedLater() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        wallets.refuses = A;
        assertThrows(IllegalStateException.class, () -> escrow.payWinner("m", A, 0));
        wallets.refuses = null;
        assertEquals(1, recover(new Escrow(store, wallets, "here")));
        assertEquals(500, wallets.balance.get(A));
        assertEquals(500, wallets.balance.get(B));
    }

    @Test
    void anotherServersMatchesAreLeftAlone() {
        Wallets wallets = new Wallets(500, 500);
        Escrow there = new Escrow(store, wallets, "there");
        there.hold("m", List.of(A, B), 100);
        assertEquals(0, recover(new Escrow(store, wallets, "here")));
        assertEquals(200, there.payWinner("m", A, 0));
    }

    @Test
    void feeComesFromRankTable() {
        assertEquals(3, Fees.percent(5, Map.of("vip", 3, "mvp", 1), permission -> permission.equals("vip")));
        assertEquals(1, Fees.percent(5, Map.of("vip", 3, "mvp", 1), permission -> true));
        assertEquals(5, Fees.percent(5, Map.of("vip", 3), permission -> false));
    }

    @Test
    void aMatchBeingPlayedIsNotRecovered() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(store, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        assertEquals(0, recover(escrow));
        assertEquals(200, escrow.payWinner("m", A, 0));
    }

    @Test
    void winnerIsPaidEvenIfNothingCouldBeSaved() {
        Wallets wallets = new Wallets(500, 500);
        Escrow escrow = new Escrow(new DataStore() {
            @Override
            public void save(String collection, String id, Map<String, Object> record) {
            }

            @Override
            public Optional<Map<String, Object>> load(String collection, String id) {
                return Optional.empty();
            }

            @Override
            public void delete(String collection, String id) {
            }

            @Override
            public List<Map<String, Object>> loadAll(String collection) {
                return List.of();
            }
        }, wallets, "here");
        escrow.hold("m", List.of(A, B), 100);
        assertEquals(200, escrow.payWinner("m", A, 0));
        assertEquals(600, wallets.balance.get(A));
    }
}
