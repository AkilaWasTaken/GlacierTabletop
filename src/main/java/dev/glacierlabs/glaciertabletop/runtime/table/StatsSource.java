package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.List;
import java.util.UUID;

public interface StatsSource {
    record Line(int wins, int losses, int draws, int rating, int best) {
        public int played() {
            return wins + losses + draws;
        }
    }

    record Ranked(String name, int rating, int wins) {
    }

    Line line(UUID player, String gameId);

    int rating(UUID player, String gameId);

    List<Ranked> top(String gameId, int limit);
}
