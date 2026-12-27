package dev.glacierlabs.glaciertabletop.runtime.games.tictactoe;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

public final class TicTacToeRules implements GameRules<LineState> {
    @Override
    public String id() {
        return "tictactoe";
    }

    @Override
    public LineState start(int seats, Random random) {
        return LineState.empty(3, 3, 3);
    }

    @Override
    public List<Move> legalMoves(LineState state, int seat) {
        return state.turn() != seat ? List.of()
                : IntStream.range(0, 9).filter(cell -> state.at(cell) < 0).mapToObj(Move::at).toList();
    }

    @Override
    public LineState apply(LineState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        return state.place(move.to(), seat);
    }

    @Override
    public Move autoMove(LineState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        for (int side : new int[]{seat, 1 - seat}) {
            for (Move move : moves) {
                if (!state.line(move.to(), side, 3).isEmpty()) {
                    return move;
                }
            }
        }
        return moves.get(random.nextInt(moves.size()));
    }
}
