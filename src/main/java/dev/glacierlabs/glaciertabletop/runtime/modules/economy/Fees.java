package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import java.util.Map;
import java.util.function.Predicate;

public final class Fees {
    private Fees() {
    }

    public static int percent(int base, Map<String, ? extends Number> ranks, Predicate<String> hasPermission) {
        int best = base;
        for (Map.Entry<String, ? extends Number> rank : ranks.entrySet()) {
            if (rank.getValue().intValue() < best && hasPermission.test(rank.getKey())) {
                best = rank.getValue().intValue();
            }
        }
        return Math.max(0, Math.min(100, best));
    }

    public static long fee(long pot, int percent) {
        return pot * Math.max(0, Math.min(100, percent)) / 100;
    }
}
