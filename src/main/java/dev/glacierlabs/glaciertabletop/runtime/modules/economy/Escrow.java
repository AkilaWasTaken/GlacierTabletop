package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Escrow {
    public static final String COLLECTION = "escrow";
    private static final String SESSION = "session";

    public record Held(String matchId, List<UUID> taken, long each) {
        public Held {
            taken = List.copyOf(taken);
        }
    }

    private final DataStore store;
    private final StakeProvider provider;
    private final String server;
    private final String session = UUID.randomUUID().toString();
    private final Map<String, Held> live = new HashMap<>();

    public Escrow(DataStore store, StakeProvider provider, String server) {
        this.store = store;
        this.provider = provider;
        this.server = server;
    }

    public synchronized Optional<UUID> hold(String matchId, List<UUID> seats, long each) {
        List<UUID> taken = new ArrayList<>();
        for (UUID seat : seats) {
            if (!take(seat, each)) {
                giveBack(new Held(matchId, taken, each));
                return Optional.of(seat);
            }
            taken.add(seat);
            save(new Held(matchId, taken, each));
        }
        live.put(matchId, new Held(matchId, taken, each));
        return Optional.empty();
    }

    private boolean take(UUID seat, long each) {
        try {
            return provider.take(seat, each);
        } catch (RuntimeException broken) {
            Logger.getLogger("GlacierTabletop").log(Level.WARNING, "The currency plugin failed to charge " + seat + ".", broken);
            return false;
        }
    }

    public synchronized long payWinner(String matchId, UUID winner, int feePercent) {
        Held held = live.remove(matchId);
        if (held == null) {
            return 0;
        }
        long pot = held.each() * held.taken().size();
        long prize = pot - Fees.fee(pot, feePercent);
        if (prize > 0) {
            provider.give(winner, prize);
        }
        store.delete(COLLECTION, matchId);
        return prize;
    }

    public synchronized List<UUID> refund(String matchId) {
        Held held = live.remove(matchId);
        return held == null ? List.of() : giveBack(held);
    }

    public List<Held> claimUnfinished() {
        List<Held> claimed = new ArrayList<>();
        for (Map<String, Object> record : store.loadAll(COLLECTION)) {
            if (record.get("id") == null || session.equals(record.get(SESSION))
                    || !ServerIdentity.owns(record.get(ServerIdentity.FIELD), server)) {
                continue;
            }
            String id = record.get("id").toString();
            Object revision = record.get(DataStore.REVISION);
            Map<String, Object> mine = new HashMap<>(record);
            mine.put(SESSION, session);
            mine.put(DataStore.REVISION, UUID.randomUUID().toString());
            if (store.compareAndSet(COLLECTION, id, revision == null ? DataStore.LEGACY_REVISION : revision.toString(), mine)) {
                claimed.add(new Held(id, players(record.get("taken")), number(record.get("each"))));
            }
        }
        return claimed;
    }

    public synchronized int refund(List<Held> claimed) {
        return (int) claimed.stream().filter(held -> !giveBack(held).isEmpty()).count();
    }

    private List<UUID> giveBack(Held held) {
        List<UUID> returned = new ArrayList<>();
        List<UUID> failed = new ArrayList<>();
        for (UUID player : held.taken()) {
            try {
                provider.give(player, held.each());
                returned.add(player);
            } catch (RuntimeException unpaid) {
                failed.add(player);
            }
        }
        if (failed.isEmpty()) {
            store.delete(COLLECTION, held.matchId());
        } else {
            save(new Held(held.matchId(), failed, held.each()));
        }
        return returned;
    }

    private void save(Held held) {
        Map<String, Object> record = new HashMap<>();
        record.put("id", held.matchId());
        record.put("each", held.each());
        record.put("taken", held.taken().stream().map(UUID::toString).toList());
        record.put(SESSION, session);
        record.put(ServerIdentity.FIELD, server);
        record.put(DataStore.REVISION, UUID.randomUUID().toString());
        store.save(COLLECTION, held.matchId(), record);
    }

    private static List<UUID> players(Object value) {
        List<UUID> players = new ArrayList<>();
        if (value instanceof List<?> ids) {
            for (Object id : ids) {
                try {
                    players.add(UUID.fromString(String.valueOf(id)));
                } catch (IllegalArgumentException broken) {
                    continue;
                }
            }
        }
        return players;
    }

    private static long number(Object value) {
        try {
            return value instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException broken) {
            return 0;
        }
    }
}
