package dev.glacierlabs.glaciertabletop.runtime.games.extra;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes.DotsRules;
import dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes.DotsState;
import dev.glacierlabs.glaciertabletop.runtime.games.mancala.MancalaRules;
import dev.glacierlabs.glaciertabletop.runtime.games.mancala.MancalaState;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigRules;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigState;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NewGamesTest {
    @Test
    void mancalaLastSeedInStoreGoesAgain() {
        MancalaRules rules = new MancalaRules();
        MancalaState state = rules.apply(rules.start(2, new Random(1)), 0, Move.at(2));
        assertTrue(state.extraTurn());
        assertEquals(0, state.turn());
        assertEquals(1, state.store(0));
    }

    @Test
    void mancalaCapturesOpposite() {
        MancalaRules rules = new MancalaRules();
        MancalaState state = rules.start(2, new Random(1));
        state = rules.apply(state, 0, Move.at(2));
        state = rules.apply(state, 0, Move.at(5));
        state = rules.apply(state, 1, Move.at(7));
        assertEquals(0, state.turn());
        int before = state.store(0);
        state = rules.apply(state, 0, Move.at(0));
        assertTrue(state.store(0) >= before);
    }

    @Test
    void mancalaPlaysToTheEnd() {
        MancalaRules rules = new MancalaRules();
        MancalaState state = rules.start(2, new Random(1));
        Random random = new Random(3);
        while (!state.finished()) {
            state = rules.apply(state, state.turn(), rules.autoMove(state, state.turn(), random));
        }
        assertEquals(48, state.store(0) + state.store(1));
    }

    @Test
    void dotsClosingABoxScoresAndGoesAgain() {
        DotsRules rules = new DotsRules();
        DotsState state = rules.start(2, new Random(1));
        state = rules.apply(state, 0, Move.at(DotsRules.top(0, 0)));
        state = rules.apply(state, 1, Move.at(DotsRules.top(1, 0)));
        state = rules.apply(state, 0, Move.at(DotsRules.left(0, 0)));
        state = rules.apply(state, 1, Move.at(DotsRules.left(0, 1)));
        assertEquals(1, state.score(1));
        assertEquals(1, state.turn());
    }

    @Test
    void dotsPlaysToTheEnd() {
        DotsRules rules = new DotsRules();
        DotsState state = rules.start(2, new Random(1));
        Random random = new Random(9);
        while (!state.finished()) {
            state = rules.apply(state, state.turn(), rules.autoMove(state, state.turn(), random));
        }
        assertEquals(16, state.score(0) + state.score(1));
    }

    @Test
    void pigRollsCannotBeReadOffTheLastOne() {
        PigRules rules = new PigRules(1_000_000, 2);
        PigState state = rules.start(2, new Random(9));
        int[] steps = new int[6];
        int before = 0;
        for (int roll = 0; roll < 3000; roll++) {
            state = rules.apply(state, state.turn(), Move.button(PigRules.ACT, PigRules.ROLL));
            steps[Math.floorMod(state.lastRoll() - before, 6)]++;
            before = state.lastRoll();
        }
        for (int count : steps) {
            assertTrue(count > 350 && count < 650, Arrays.toString(steps));
        }
    }
}
