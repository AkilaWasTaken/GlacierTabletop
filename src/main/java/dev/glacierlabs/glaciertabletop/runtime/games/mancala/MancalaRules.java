package dev.glacierlabs.glaciertabletop.runtime.games.mancala;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class MancalaRules implements GameRules<MancalaState> {
    public static final int PITS = 6;
    public static final int TOTAL = 14;
    private final int seeds;

    public MancalaRules() {
        this(4);
    }

    public MancalaRules(int seeds) {
        this.seeds = Math.max(1, Math.min(12, seeds));
    }

    public static int store(int seat) {
        return seat == 0 ? PITS : TOTAL - 1;
    }

    public static int owner(int pit) {
        return pit <= PITS ? 0 : 1;
    }

    public static int opposite(int pit) {
        return 2 * PITS - pit;
    }

    @Override
    public String id() {
        return "mancala";
    }

    @Override
    public MancalaState start(int seats, Random random) {
        int[] pits = new int[TOTAL];
        for (int pit = 0; pit < TOTAL; pit++) {
            pits[pit] = pit == store(0) || pit == store(1) ? 0 : seeds;
        }
        return new MancalaState(pits, 0, Outcome.running(), -1, List.of(), false, 0);
    }

    @Override
    public List<Move> legalMoves(MancalaState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        int first = seat == 0 ? 0 : PITS + 1;
        for (int pit = first; pit < first + PITS; pit++) {
            if (state.seeds(pit) > 0) {
                moves.add(Move.at(pit));
            }
        }
        return moves;
    }

    @Override
    public MancalaState apply(MancalaState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[] pits = state.pits();
        int hand = pits[move.to()];
        pits[move.to()] = 0;
        int pit = move.to();
        List<Integer> sown = new ArrayList<>();
        while (hand > 0) {
            pit = (pit + 1) % TOTAL;
            if (pit == store(1 - seat)) {
                continue;
            }
            pits[pit]++;
            sown.add(pit);
            hand--;
        }
        int captured = 0;
        if (pit != store(seat) && owner(pit) == seat && pits[pit] == 1 && pits[opposite(pit)] > 0) {
            captured = pits[opposite(pit)] + 1;
            pits[store(seat)] += captured;
            pits[pit] = 0;
            pits[opposite(pit)] = 0;
        }
        boolean extra = pit == store(seat);
        Outcome outcome = Outcome.running();
        if (empty(pits, 0) || empty(pits, 1)) {
            for (int side = 0; side < 2; side++) {
                int first = side == 0 ? 0 : PITS + 1;
                for (int p = first; p < first + PITS; p++) {
                    pits[store(side)] += pits[p];
                    pits[p] = 0;
                }
            }
            int a = pits[store(0)];
            int b = pits[store(1)];
            outcome = a == b ? Outcome.draw("score") : Outcome.win(a > b ? 0 : 1, "score");
        }
        return new MancalaState(pits, extra ? seat : 1 - seat, outcome, pit, sown, extra, captured);
    }

    private static boolean empty(int[] pits, int seat) {
        int first = seat == 0 ? 0 : PITS + 1;
        for (int pit = first; pit < first + PITS; pit++) {
            if (pits[pit] > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Move autoMove(MancalaState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        Move best = moves.get(random.nextInt(moves.size()));
        int bestGain = -1;
        for (Move move : moves) {
            MancalaState next = apply(state, seat, move);
            int gain = next.store(seat) - state.store(seat) + (next.extraTurn() ? 3 : 0);
            if (gain > bestGain) {
                bestGain = gain;
                best = move;
            }
        }
        return best;
    }

    @Override
    public int autoSteps() {
        return 8;
    }
}
