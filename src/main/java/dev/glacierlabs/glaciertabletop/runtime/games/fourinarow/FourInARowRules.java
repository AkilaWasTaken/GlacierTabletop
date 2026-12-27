package dev.glacierlabs.glaciertabletop.runtime.games.fourinarow;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

public final class FourInARowRules implements GameRules<LineState> {
    public static final int COLUMNS = 7;
    public static final int ROWS = 6;
    public static final String DROP = "drop";

    public static Move drop(int column) {
        return new Move(DROP, -1, column, 0);
    }

    public static int topFree(LineState state, int column) {
        for (int cell = (ROWS - 1) * COLUMNS + column; cell >= 0; cell -= COLUMNS) {
            if (state.at(cell) < 0) {
                return cell;
            }
        }
        return -1;
    }

    @Override
    public String id() {
        return "fourinarow";
    }

    @Override
    public LineState start(int seats, Random random) {
        return LineState.empty(COLUMNS, ROWS, 4);
    }

    @Override
    public List<Move> legalMoves(LineState state, int seat) {
        return state.turn() != seat ? List.of() : IntStream.range(0, COLUMNS)
                .filter(column -> topFree(state, column) >= 0).mapToObj(FourInARowRules::drop).toList();
    }

    @Override
    public LineState apply(LineState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        return state.place(topFree(state, move.to()), seat);
    }

    @Override
    public Move autoMove(LineState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        for (int side : new int[]{seat, 1 - seat}) {
            for (Move move : moves) {
                if (!state.line(topFree(state, move.to()), side, 4).isEmpty()) {
                    return move;
                }
            }
        }
        return moves.get(random.nextInt(moves.size()));
    }
}
