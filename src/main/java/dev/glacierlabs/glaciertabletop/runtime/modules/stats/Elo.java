package dev.glacierlabs.glaciertabletop.runtime.modules.stats;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class Elo {
    private Elo() {
    }

    static Map<UUID, Integer> changes(Map<UUID, Integer> ratings, UUID winner, int kFactor) {
        Map<UUID, Integer> changes = new HashMap<>();
        if (winner == null) {
            if (ratings.size() == 2) {
                int sum = ratings.values().stream().mapToInt(Integer::intValue).sum();
                ratings.forEach((player, rating) -> changes.put(player,
                        (int) Math.rint(kFactor * (0.5 - expected(rating, sum - rating)))));
            }
            return changes;
        }
        int losers = ratings.size() - 1;
        ratings.forEach((player, rating) -> {
            if (!player.equals(winner)) {
                int change = (int) Math.rint(kFactor * expected(rating, ratings.get(winner)) / losers);
                changes.put(player, -change);
                changes.merge(winner, change, Integer::sum);
            }
        });
        return changes;
    }

    private static double expected(int rating, int rival) {
        return 1 / (1 + Math.pow(10, (rival - rating) / 400.0));
    }
}
