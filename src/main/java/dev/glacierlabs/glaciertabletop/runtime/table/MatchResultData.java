package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;
import java.util.UUID;

public record MatchResultData(String matchId, String gameId, List<UUID> seats, Outcome outcome, long stakeEach,
                              long pot, String reason, boolean voided) {
    public MatchResultData {
        seats = List.copyOf(seats);
    }

    public UUID winner() {
        return outcome.kind() == Outcome.Kind.WIN && outcome.winner() >= 0 ? seats.get(outcome.winner()) : null;
    }
}
