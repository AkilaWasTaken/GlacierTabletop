package dev.glacierlabs.glaciertabletop.runtime.games.memory;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class MemoryRules implements GameRules<MemoryState> {
    public static final int COLUMNS = 6;
    public static final int ROWS = 4;
    public static final int PAIRS = COLUMNS * ROWS / 2;

    @Override
    public String id() {
        return "memory";
    }

    @Override
    public int autoSteps() {
        return 2;
    }

    @Override
    public MemoryState start(int seats, Random random) {
        int[] values = new int[PAIRS * 2];
        for (int i = 0; i < values.length; i++) {
            values[i] = i / 2;
        }
        for (int i = values.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = values[i];
            values[i] = values[j];
            values[j] = t;
        }
        int[] owner = new int[values.length];
        Arrays.fill(owner, -1);
        return new MemoryState(values, owner, -1, null, new int[2], 0, 0, Outcome.running());
    }

    @Override
    public List<Move> legalMoves(MemoryState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        for (int card = 0; card < state.values.length; card++) {
            if (state.owner[card] < 0 && card != state.first) {
                moves.add(Move.at(card));
            }
        }
        return moves;
    }

    @Override
    public MemoryState apply(MemoryState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int card = move.to();
        if (state.first < 0) {
            return new MemoryState(state.values, state.owner, card, null, state.score, state.streak, seat, state.outcome());
        }
        int[] owner = state.owner.clone();
        int[] score = state.score.clone();
        if (state.values[card] == state.values[state.first]) {
            owner[card] = seat;
            owner[state.first] = seat;
            score[seat]++;
            Outcome outcome = Outcome.running();
            if (score[0] + score[1] == PAIRS) {
                outcome = score[0] == score[1] ? Outcome.draw("pairs") : Outcome.win(score[0] > score[1] ? 0 : 1, "pairs");
            }
            return new MemoryState(state.values, owner, -1, null, score, state.streak + 1, seat, outcome);
        }
        return new MemoryState(state.values, owner, -1, new int[]{state.first, card}, score, 0, 1 - seat, Outcome.running());
    }

    @Override
    public Move autoMove(MemoryState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        return moves.get(random.nextInt(moves.size()));
    }
}
