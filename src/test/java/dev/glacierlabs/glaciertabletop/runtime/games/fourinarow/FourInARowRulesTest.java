package dev.glacierlabs.glaciertabletop.runtime.games.fourinarow;

import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FourInARowRulesTest {
    private final FourInARowRules rules = new FourInARowRules();

    private LineState play(int... columns) {
        LineState state = rules.start(2, new Random(1));
        for (int column : columns) {
            state = rules.apply(state, state.turn(), FourInARowRules.drop(column));
        }
        return state;
    }

    @Test
    void discFallsToBottom() {
        LineState state = play(3);
        assertEquals(0, state.at(38));
        assertEquals(38, state.lastCell());
    }

    @Test
    void discsStack() {
        assertEquals(1, play(3, 3).at(31));
    }

    @Test
    void diagonalWins() {
        LineState state = play(0, 1, 1, 2, 2, 3, 2, 3, 3, 6, 3);
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
        assertEquals(4, state.outcome().line().size());
    }

    @Test
    void verticalWinLineIsReported() {
        LineState state = play(0, 1, 0, 1, 0, 1, 0);
        assertEquals(List.of(14, 21, 28, 35), state.outcome().line());
    }

    @Test
    void fullColumnIllegal() {
        LineState state = play(0, 0, 0, 0, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, state.turn(), FourInARowRules.drop(0)));
    }

    @Test
    void fullBoardDraws() {
        LineState state = play(1, 1, 4, 2, 3, 3, 4, 2, 2, 5, 6, 2, 3, 4, 2, 4, 6, 5, 1, 0, 1, 5, 3, 4, 4, 1, 1,
                6, 2, 6, 6, 6, 0, 0, 3, 0, 5, 3, 0, 0, 5, 5);
        assertEquals(Outcome.Kind.DRAW, state.outcome().kind());
    }
}
