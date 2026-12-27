package dev.glacierlabs.glaciertabletop.runtime.modules.stats;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EloTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    private static Map<UUID, Integer> ratings(int... values) {
        Map<UUID, Integer> ratings = new LinkedHashMap<>();
        UUID[] players = {A, B, C};
        for (int i = 0; i < values.length; i++) {
            ratings.put(players[i], values[i]);
        }
        return ratings;
    }

    @Test
    void evenPlayersMoveHalfTheFactor() {
        assertEquals(Map.of(A, 16, B, -16), Elo.changes(ratings(1000, 1000), A, 32));
    }

    @Test
    void beatingAStrongerPlayerPaysMore() {
        assertTrue(Elo.changes(ratings(1000, 1400), A, 32).get(A) > 16);
        assertTrue(Elo.changes(ratings(1400, 1000), A, 32).get(A) < 16);
    }

    @Test
    void aDrawPullsRatingsTogether() {
        Map<UUID, Integer> changes = Elo.changes(ratings(1200, 1000), null, 32);
        assertTrue(changes.get(A) < 0);
        assertEquals(0, changes.get(A) + changes.get(B));
    }

    @Test
    void groupGamesNeverCreateRating() {
        Map<UUID, Integer> changes = Elo.changes(ratings(1100, 1000, 900), B, 32);
        assertEquals(0, changes.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(changes.get(B) > 0 && changes.get(A) < 0 && changes.get(C) < 0);
    }

    @Test
    void groupDrawsLeaveRatingsAlone() {
        assertTrue(Elo.changes(ratings(1100, 1000, 900), null, 32).isEmpty());
    }
}
