package dev.glacierlabs.glaciertabletop.runtime.games.rps;

import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RpsRulesTest {
    private final RpsRules rules = new RpsRules(3);

    private RpsState round(RpsState state, int first, int second) {
        state = rules.apply(state, 0, RpsRules.pick(first));
        return rules.apply(state, 1, RpsRules.pick(second));
    }

    @Test
    void rockBeatsScissors() {
        RpsState state = round(rules.start(2, new Random(1)), RpsRules.ROCK, RpsRules.SCISSORS);
        assertEquals(1, state.wins(0));
        assertEquals(0, state.lastWinner());
    }

    @Test
    void tieReplaysRound() {
        RpsState state = round(rules.start(2, new Random(1)), RpsRules.PAPER, RpsRules.PAPER);
        assertEquals(0, state.wins(0) + state.wins(1));
        assertEquals(-1, state.lastWinner());
        assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
    }

    @Test
    void bestOfThreeEndsAtTwo() {
        RpsState state = round(rules.start(2, new Random(1)), RpsRules.PAPER, RpsRules.ROCK);
        assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
        state = round(state, RpsRules.SCISSORS, RpsRules.PAPER);
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
    }

    @Test
    void viewHidesPickBeforeReveal() {
        RpsState state = rules.apply(rules.start(2, new Random(1)), 0, RpsRules.pick(RpsRules.ROCK));
        assertEquals(-1, state.visiblePick(1, 0));
        assertTrue(state.picked(0));
        assertEquals(RpsRules.ROCK, state.visiblePick(0, 0));
    }

    @Test
    void cannotPickTwice() {
        RpsState state = rules.apply(rules.start(2, new Random(1)), 0, RpsRules.pick(RpsRules.ROCK));
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, 0, RpsRules.pick(RpsRules.PAPER)));
    }

    @Test
    void bothSeatsActAtOnce() {
        RpsState state = rules.start(2, new Random(1));
        assertEquals(-1, state.turn());
        assertEquals(3, rules.legalMoves(state, 0).size());
        assertEquals(3, rules.legalMoves(state, 1).size());
    }
}
