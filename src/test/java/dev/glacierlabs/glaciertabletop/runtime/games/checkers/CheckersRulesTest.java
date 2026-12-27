package dev.glacierlabs.glaciertabletop.runtime.games.checkers;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckersRulesTest {
    private final CheckersRules rules = new CheckersRules();

    private static int[] empty() {
        int[] cells = new int[64];
        Arrays.fill(cells, -1);
        return cells;
    }

    private static Move only(List<Move> moves) {
        assertEquals(1, moves.size(), moves::toString);
        return moves.get(0);
    }

    @Test
    void openingHasSevenMoves() {
        assertEquals(7, rules.legalMoves(rules.start(2, new Random(1)), 0).size());
    }

    @Test
    void captureIsForced() {
        int[] cells = empty();
        cells[42] = CheckersRules.MAN_0;
        cells[46] = CheckersRules.MAN_0;
        cells[33] = CheckersRules.MAN_1;
        Move move = only(rules.legalMoves(CheckersRules.position(cells, 0), 0));
        assertEquals(CheckersRules.JUMP, move.kind());
        assertEquals(42, move.from());
        assertEquals(24, move.to());
        assertEquals(33, move.extra());
    }

    @Test
    void multiJumpKeepsTurn() {
        int[] cells = empty();
        cells[56] = CheckersRules.MAN_0;
        cells[49] = CheckersRules.MAN_1;
        cells[35] = CheckersRules.MAN_1;
        cells[5] = CheckersRules.MAN_1;
        CheckersState state = CheckersRules.position(cells, 0);
        state = rules.apply(state, 0, only(rules.legalMoves(state, 0)));
        assertEquals(0, state.turn());
        assertEquals(42, state.pendingFrom());
        assertEquals(-1, state.at(49));
        Move next = only(rules.legalMoves(state, 0));
        assertEquals(42, next.from());
        assertEquals(28, next.to());
        state = rules.apply(state, 0, next);
        assertEquals(1, state.turn());
        assertEquals(-1, state.pendingFrom());
    }

    @Test
    void promotionEndsTurn() {
        int[] cells = empty();
        cells[17] = CheckersRules.MAN_0;
        cells[10] = CheckersRules.MAN_1;
        cells[12] = CheckersRules.MAN_1;
        CheckersState state = rules.apply(CheckersRules.position(cells, 0), 0, new Move(CheckersRules.JUMP, 17, 3, 10));
        assertEquals(CheckersRules.KING_0, state.at(3));
        assertEquals(1, state.turn());
    }

    @Test
    void noMovesLoses() {
        int[] cells = empty();
        cells[42] = CheckersRules.MAN_0;
        cells[33] = CheckersRules.MAN_1;
        CheckersState state = rules.apply(CheckersRules.position(cells, 0), 0, new Move(CheckersRules.JUMP, 42, 24, 33));
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
    }

    @Test
    void fortyQuietPliesDraw() {
        int[] cells = empty();
        cells[56] = CheckersRules.KING_0;
        cells[7] = CheckersRules.KING_1;
        CheckersState state = CheckersRules.position(cells, 0);
        int[][] paths = {{56, 49}, {7, 14}};
        for (int ply = 0; ply < CheckersRules.QUIET_PLIES; ply++) {
            assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
            int seat = state.turn();
            int[] path = paths[seat];
            int from = state.at(path[0]) >= 0 ? path[0] : path[1];
            int to = from == path[0] ? path[1] : path[0];
            state = rules.apply(state, seat, Move.of(from, to));
        }
        assertEquals(Outcome.Kind.DRAW, state.outcome().kind());
    }

    @Test
    void menMoveOnlyForward() {
        int[] cells = empty();
        cells[42] = CheckersRules.MAN_0;
        cells[5] = CheckersRules.MAN_1;
        List<Move> moves = rules.legalMoves(CheckersRules.position(cells, 0), 0);
        assertTrue(moves.stream().allMatch(move -> move.to() < 42));
    }
}
