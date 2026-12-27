package dev.glacierlabs.glaciertabletop.runtime.games.tictactoe;

import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicTacToeRulesTest {
    private final TicTacToeRules rules = new TicTacToeRules();

    private LineState play(int... cells) {
        LineState state = rules.start(2, new Random(1));
        for (int cell : cells) {
            state = rules.apply(state, state.turn(), Move.at(cell));
        }
        return state;
    }

    @Test
    void rowWins() {
        LineState state = play(0, 3, 1, 4, 2);
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
        assertEquals(List.of(0, 1, 2), state.outcome().line());
    }

    @Test
    void fullBoardDraws() {
        assertEquals(Outcome.Kind.DRAW, play(0, 1, 2, 4, 3, 5, 7, 6, 8).outcome().kind());
    }

    @Test
    void occupiedCellIllegal() {
        LineState state = play(0);
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, 1, Move.at(0)));
    }

    @Test
    void outOfTurnHasNoMoves() {
        assertTrue(rules.legalMoves(rules.start(2, new Random(1)), 1).isEmpty());
    }

    @Test
    void autoMoveIsLegal() {
        LineState state = play(4);
        Move move = rules.autoMove(state, 1, new Random(3));
        assertTrue(rules.legalMoves(state, 1).contains(move));
    }

    @Test
    void finishedGameHasNoMoves() {
        assertTrue(rules.legalMoves(play(0, 3, 1, 4, 2), 1).isEmpty());
    }
}
