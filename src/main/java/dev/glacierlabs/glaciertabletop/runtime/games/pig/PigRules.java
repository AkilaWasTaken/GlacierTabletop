package dev.glacierlabs.glaciertabletop.runtime.games.pig;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

public final class PigRules implements GameRules<PigState> {
    public static final int ROLL = 1;
    public static final int HOLD = 2;
    public static final String ACT = "act";
    private final int target;
    private final int maxSeats;

    public PigRules() {
        this(50, 6);
    }

    public PigRules(int target, int maxSeats) {
        this.target = Math.max(10, target);
        this.maxSeats = Math.max(2, Math.min(6, maxSeats));
    }

    @Override
    public String id() {
        return "pig";
    }

    @Override
    public int maxSeats() {
        return maxSeats;
    }

    @Override
    public int autoSteps() {
        return 12;
    }

    @Override
    public PigState start(int seats, Random random) {
        return new PigState(new int[seats], new boolean[seats], 0, 0, 0, 0, -1, random.nextLong(), target, Outcome.running());
    }

    @Override
    public List<Move> legalMoves(PigState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        moves.add(Move.button(ACT, ROLL));
        if (state.pot > 0) {
            moves.add(Move.button(ACT, HOLD));
        }
        return moves;
    }

    private static int next(PigState state, int from) {
        for (int step = 1; step <= state.scores.length; step++) {
            int seat = (from + step) % state.scores.length;
            if (!state.out[seat]) {
                return seat;
            }
        }
        return from;
    }

    @Override
    public PigState apply(PigState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[] scores = state.scores.clone();
        if (move.to() == HOLD) {
            scores[seat] += state.pot;
            Outcome outcome = scores[seat] >= state.target ? Outcome.win(seat, "target") : Outcome.running();
            return new PigState(scores, state.out, next(state, seat), 0, state.lastRoll, state.rolls, -1, state.seed,
                    state.target, outcome);
        }
        int roll = new SplittableRandom(state.seed + state.rolls).nextInt(6) + 1;
        int rolls = state.rolls + 1;
        if (roll == 1) {
            return new PigState(scores, state.out, next(state, seat), 0, roll, rolls, seat, state.seed, state.target,
                    Outcome.running());
        }
        int pot = state.pot + roll;
        if (scores[seat] + pot >= state.target) {
            scores[seat] += pot;
            return new PigState(scores, state.out, seat, 0, roll, rolls, -1, state.seed, state.target,
                    Outcome.win(seat, "target"));
        }
        return new PigState(scores, state.out, seat, pot, roll, rolls, -1, state.seed, state.target, Outcome.running());
    }

    @Override
    public boolean out(PigState state, int seat) {
        return state.out[seat];
    }

    @Override
    public PigState leave(PigState state, int seat) {
        boolean[] out = state.out.clone();
        out[seat] = true;
        int alive = 0;
        int last = -1;
        for (int s = 0; s < out.length; s++) {
            if (!out[s]) {
                alive++;
                last = s;
            }
        }
        PigState marked = new PigState(state.scores, out, state.turn(), state.pot, state.lastRoll, state.rolls, state.busted,
                state.seed, state.target, Outcome.running());
        if (alive <= 1) {
            return new PigState(state.scores, out, last, 0, state.lastRoll, state.rolls, -1, state.seed, state.target,
                    Outcome.win(last, "last"));
        }
        if (state.turn() == seat) {
            return new PigState(state.scores, out, next(marked, seat), 0, state.lastRoll, state.rolls, -1, state.seed,
                    state.target, Outcome.running());
        }
        return marked;
    }

    @Override
    public Move autoMove(PigState state, int seat, Random random) {
        return state.pot >= 15 ? Move.button(ACT, HOLD) : Move.button(ACT, ROLL);
    }
}
