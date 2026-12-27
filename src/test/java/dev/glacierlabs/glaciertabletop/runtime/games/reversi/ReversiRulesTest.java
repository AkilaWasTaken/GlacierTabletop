package dev.glacierlabs.glaciertabletop.runtime.games.reversi;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReversiRulesTest {
    private final ReversiRules rules = new ReversiRules();

    private static int[] empty() {
        int[] cells = new int[64];
        Arrays.fill(cells, -1);
        return cells;
    }

    @Test
    void openingHasFourMoves() {
        Set<Integer> targets = rules.legalMoves(rules.start(2, new Random(1)), 0).stream()
                .map(Move::to).collect(Collectors.toSet());
        assertEquals(Set.of(19, 26, 37, 44), targets);
    }

    @Test
    void moveFlipsLine() {
        ReversiState state = rules.apply(rules.start(2, new Random(1)), 0, Move.at(19));
        assertEquals(0, state.at(19));
        assertEquals(0, state.at(27));
        assertEquals(List.of(27), state.lastFlips());
        assertEquals(1, state.turn());
    }

    @Test
    void flipsReportedInOrder() {
        int[] cells = empty();
        cells[0] = 0;
        cells[1] = 1;
        cells[2] = 1;
        cells[63] = 1;
        cells[62] = 0;
        ReversiState state = rules.apply(ReversiRules.position(cells, 0), 0, Move.at(3));
        assertEquals(List.of(2, 1), state.lastFlips());
    }

    @Test
    void passWhenNoMoves() {
        int[] cells = empty();
        cells[0] = 0;
        cells[1] = 1;
        cells[56] = 0;
        cells[57] = 1;
        ReversiState state = rules.apply(ReversiRules.position(cells, 0), 0, Move.at(2));
        assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
        assertEquals(0, state.turn());
        assertTrue(state.passed());
        assertTrue(rules.legalMoves(state, 1).isEmpty());
    }

    @Test
    void bothStuckEndsByCount() {
        int[] cells = empty();
        cells[0] = 0;
        cells[1] = 1;
        ReversiState state = rules.apply(ReversiRules.position(cells, 0), 0, Move.at(2));
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
        assertEquals(3, state.count(0));
    }

    @Test
    void autoMoveTakesTheMostDiscs() {
        int[] cells = empty();
        cells[0] = 0;
        cells[1] = 1;
        cells[2] = 1;
        cells[16] = 0;
        cells[17] = 1;
        Move move = rules.autoMove(ReversiRules.position(cells, 0), 0, new Random(2));
        assertEquals(3, move.to());
    }
}
