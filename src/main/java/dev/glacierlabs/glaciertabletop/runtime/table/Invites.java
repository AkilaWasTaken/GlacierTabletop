package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Invites {
    public record Invite(UUID from, String fromName, UUID to, String gameId, long stake, long at) {
    }

    static final long AGAIN_MILLIS = 5_000;
    private final long ttl;
    private final Map<UUID, Map<UUID, Invite>> byInvitee = new ConcurrentHashMap<>();

    public Invites(long ttlMillis) {
        this.ttl = ttlMillis;
    }

    public boolean invite(UUID from, String fromName, UUID to, String gameId, long stake, long now) {
        Map<UUID, Invite> theirs = byInvitee.computeIfAbsent(to, key -> new ConcurrentHashMap<>());
        Invite last = theirs.get(from);
        if (last != null && now - last.at() < AGAIN_MILLIS) {
            return false;
        }
        theirs.put(from, new Invite(from, fromName, to, gameId, stake, now));
        return true;
    }

    public Optional<Invite> accept(UUID to, UUID from, long now) {
        Map<UUID, Invite> mine = byInvitee.get(to);
        Invite invite = mine == null ? null : mine.remove(from);
        return invite == null || now - invite.at() >= ttl ? Optional.empty() : Optional.of(invite);
    }

    public Optional<Invite> latest(UUID to, long now) {
        Map<UUID, Invite> mine = byInvitee.get(to);
        if (mine == null) {
            return Optional.empty();
        }
        return mine.values().stream().filter(invite -> now - invite.at() < ttl)
                .max(Comparator.comparingLong(Invite::at));
    }

    public List<Invite> pending(UUID to, long now) {
        Map<UUID, Invite> mine = byInvitee.get(to);
        if (mine == null) {
            return List.of();
        }
        return mine.values().stream().filter(invite -> now - invite.at() < ttl)
                .sorted(Comparator.comparingLong(Invite::at).reversed()).toList();
    }

    public boolean deny(UUID to, UUID from) {
        Map<UUID, Invite> mine = byInvitee.get(to);
        return mine != null && mine.remove(from) != null;
    }

    public void forget(UUID player) {
        byInvitee.remove(player);
        for (Map<UUID, Invite> mine : byInvitee.values()) {
            mine.remove(player);
        }
    }
}
