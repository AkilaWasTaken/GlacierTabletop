package dev.glacierlabs.glaciertabletop.runtime.games.rps;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class RpsRules implements GameRules<RpsState> {
    public static final int ROCK = 0;
    public static final int PAPER = 1;
    public static final int SCISSORS = 2;
    public static final String PICK = "pick";
    private static final int LONGEST = 11;
    private final int bestOf;

    public RpsRules(int bestOf) {
        this.bestOf = Math.max(1, Math.min(LONGEST, bestOf)) | 1;
    }

    public int bestOf() {
        return bestOf;
    }

    public static Move pick(int hand) {
        return new Move(PICK, -1, hand, 0);
    }

    @Override
    public String id() {
        return "rps";
    }

    @Override
    public RpsState start(int seats, Random random) {
        return new RpsState(new int[]{-1, -1}, new int[2], new int[]{-1, -1}, -1, 1, bestOf / 2 + 1, Outcome.running());
    }

    @Override
    public List<Move> legalMoves(RpsState state, int seat) {
        if (state.outcome().kind() != Outcome.Kind.RUNNING || state.picked(seat)) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        for (int hand = ROCK; hand <= SCISSORS; hand++) {
            moves.add(pick(hand));
        }
        return moves;
    }

    @Override
    public RpsState apply(RpsState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[] picks = state.picks.clone();
        picks[seat] = move.to();
        if (picks[0] < 0 || picks[1] < 0) {
            return new RpsState(picks, state.wins, state.lastReveal, state.lastWinner, state.round, state.target, Outcome.running());
        }
        int winner = beats(picks[0], picks[1]) ? 0 : beats(picks[1], picks[0]) ? 1 : -1;
        int[] wins = state.wins.clone();
        if (winner >= 0) {
            wins[winner]++;
        }
        Outcome outcome = winner >= 0 && wins[winner] >= state.target ? Outcome.win(winner, "rounds") : Outcome.running();
        return new RpsState(new int[]{-1, -1}, wins, picks, winner, state.round + 1, state.target, outcome);
    }

    public static boolean beats(int hand, int other) {
        return (hand - other + 3) % 3 == 1;
    }
}
