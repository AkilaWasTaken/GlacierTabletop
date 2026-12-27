package dev.glacierlabs.glaciertabletop.runtime.games.pig;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

public final class PigState extends TurnState {
    final int[] scores;
    final boolean[] out;
    final int pot;
    final int lastRoll;
    final int rolls;
    final int busted;
    final long seed;
    final int target;

    PigState(int[] scores, boolean[] out, int turn, int pot, int lastRoll, int rolls, int busted, long seed, int target,
             Outcome outcome) {
        super(turn, outcome);
        this.scores = scores;
        this.out = out;
        this.pot = pot;
        this.lastRoll = lastRoll;
        this.rolls = rolls;
        this.busted = busted;
        this.seed = seed;
        this.target = target;
    }

    public int seats() {
        return scores.length;
    }

    public int score(int seat) {
        return scores[seat];
    }

    public boolean out(int seat) {
        return out[seat];
    }

    public int pot() {
        return pot;
    }

    public int lastRoll() {
        return lastRoll;
    }

    public int rolls() {
        return rolls;
    }

    public int busted() {
        return busted;
    }

    public int target() {
        return target;
    }
}
