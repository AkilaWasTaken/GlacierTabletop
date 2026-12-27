package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class OpenTable {
    private final String id;
    private final String gameId;
    private final UUID host;
    private final String hostName;
    private final long stake;
    private final long createdAt;
    private final List<UUID> seats = new ArrayList<>();
    private final int capacity;
    private final int minimum;

    public OpenTable(String id, String gameId, UUID host, String hostName, long stake, long createdAt) {
        this(id, gameId, host, hostName, stake, createdAt, 2, 2);
    }

    public OpenTable(String id, String gameId, UUID host, String hostName, long stake, long createdAt, int capacity,
                     int minimum) {
        this.capacity = Math.max(2, capacity);
        this.minimum = Math.max(2, Math.min(this.capacity, minimum));
        this.id = id;
        this.gameId = gameId;
        this.host = host;
        this.hostName = hostName;
        this.stake = stake;
        this.createdAt = createdAt;
        seats.add(host);
    }

    public synchronized boolean join(UUID player) {
        if (full() || seats.contains(player)) {
            return false;
        }
        seats.add(player);
        return true;
    }

    public synchronized boolean full() {
        return seats.size() >= capacity;
    }

    public synchronized boolean leave(UUID player) {
        return !player.equals(host) && seats.remove(player);
    }

    public synchronized boolean ready() {
        return seats.size() >= minimum;
    }

    public synchronized boolean seated(UUID player) {
        return seats.contains(player);
    }

    public int capacity() {
        return capacity;
    }

    public int minimum() {
        return minimum;
    }

    public boolean expired(long now, long ttl) {
        return now - createdAt >= ttl;
    }

    public synchronized List<UUID> seats() {
        return List.copyOf(seats);
    }

    public String id() {
        return id;
    }

    public String gameId() {
        return gameId;
    }

    public UUID host() {
        return host;
    }

    public String hostName() {
        return hostName;
    }

    public long stake() {
        return stake;
    }

    public long createdAt() {
        return createdAt;
    }
}
