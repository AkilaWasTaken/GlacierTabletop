package dev.glacierlabs.glaciertabletop.runtime.games;

import java.util.List;
import java.util.Random;

public interface GameRules<S extends GameState> {
    String id();

    default int minSeats() {
        return 2;
    }

    default int maxSeats() {
        return 2;
    }

    S start(int seats, Random random);

    List<Move> legalMoves(S state, int seat);

    S apply(S state, int seat, Move move);

    default Move autoMove(S state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        if (moves.isEmpty()) {
            throw new IllegalStateException("Seat " + seat + " has no move");
        }
        return moves.get(random.nextInt(moves.size()));
    }

    default int autoSteps() {
        return 1;
    }

    default S leave(S state, int seat) {
        return null;
    }

    default boolean keepsClock(S before, S after, Move move) {
        return false;
    }

    default int clock(S state, int seat, int turnSeconds) {
        return turnSeconds;
    }

    default boolean out(S state, int seat) {
        return false;
    }

    default boolean strikes(S state, int seat) {
        return true;
    }

    default boolean asksChoice(Move move) {
        return false;
    }

    static IllegalArgumentException illegal(Move move) {
        return new IllegalArgumentException("Illegal move " + move);
    }
}
