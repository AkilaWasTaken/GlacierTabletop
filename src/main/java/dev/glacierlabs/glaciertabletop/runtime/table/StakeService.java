package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public interface StakeService {
    record Payout(UUID winner, long prize, List<UUID> returned, long each) {
        public static final Payout NONE = new Payout(null, 0, List.of(), 0);

        public Payout {
            returned = List.copyOf(returned);
        }
    }

    StakeService FREE = new StakeService() {
        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public String format(long amount) {
            return String.valueOf(amount);
        }

        @Override
        public long min() {
            return 0;
        }

        @Override
        public long max(Player player) {
            return 0;
        }

        @Override
        public UUID hold(String matchId, List<UUID> seats, long each) {
            return seats.isEmpty() ? null : seats.get(0);
        }

        @Override
        public Payout settle(MatchResultData result) {
            return Payout.NONE;
        }
    };

    boolean enabled();

    String format(long amount);

    long min();

    long max(Player player);

    UUID hold(String matchId, List<UUID> seats, long each);

    Payout settle(MatchResultData result);
}
