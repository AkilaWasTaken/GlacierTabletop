package dev.glacierlabs.glaciertabletop.runtime.games.mancala;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;

public final class MancalaState extends TurnState {
    private final int[] pits;
    private final int lastPit;
    private final List<Integer> sown;
    private final boolean extraTurn;
    private final int captured;

    MancalaState(int[] pits, int turn, Outcome outcome, int lastPit, List<Integer> sown, boolean extraTurn, int captured) {
        super(turn, outcome);
        this.pits = pits;
        this.lastPit = lastPit;
        this.sown = List.copyOf(sown);
        this.extraTurn = extraTurn;
        this.captured = captured;
    }

    public int seeds(int pit) {
        return pits[pit];
    }

    public int store(int seat) {
        return pits[MancalaRules.store(seat)];
    }

    public int lastPit() {
        return lastPit;
    }

    public List<Integer> sown() {
        return sown;
    }

    public boolean extraTurn() {
        return extraTurn;
    }

    public int captured() {
        return captured;
    }

    int[] pits() {
        return pits.clone();
    }
}
