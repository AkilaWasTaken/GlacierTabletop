package dev.glacierlabs.glaciertabletop.runtime.games.extra;

import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigRules;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigState;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassicGamesTest {
    @Test
    void pigReachesTargetWithManyPlayers() {
        PigRules rules = new PigRules(50, 6);
        Random random = new Random(2);
        PigState state = rules.start(5, random);
        int guard = 0;
        while (!state.finished() && guard++ < 10000) {
            state = rules.apply(state, state.turn(), rules.autoMove(state, state.turn(), random));
        }
        assertTrue(state.score(state.outcome().winner()) >= 50);
    }

    @Test
    void pigLeavingPassesTheTurn() {
        PigRules rules = new PigRules();
        PigState state = rules.leave(rules.start(3, new Random(1)), 0);
        assertEquals(1, state.turn());
        assertTrue(state.out(0));
    }
}
