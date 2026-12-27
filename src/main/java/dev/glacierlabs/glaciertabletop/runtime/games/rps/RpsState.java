package dev.glacierlabs.glaciertabletop.runtime.games.rps;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

public final class RpsState implements GameState {
    final int[] picks;
    final int[] wins;
    final int[] lastReveal;
    final int lastWinner;
    final int round;
    final int target;
    final Outcome outcome;

    RpsState(int[] picks, int[] wins, int[] lastReveal, int lastWinner, int round, int target, Outcome outcome) {
        this.picks = picks;
        this.wins = wins;
        this.lastReveal = lastReveal;
        this.lastWinner = lastWinner;
        this.round = round;
        this.target = target;
        this.outcome = outcome;
    }

    public int wins(int seat) {
        return wins[seat];
    }

    public boolean picked(int seat) {
        return picks[seat] >= 0;
    }

    public int visiblePick(int viewer, int seat) {
        return viewer == seat ? picks[seat] : -1;
    }

    public int revealed(int seat) {
        return lastReveal[seat];
    }

    public int lastWinner() {
        return lastWinner;
    }

    public int round() {
        return round;
    }

    public int target() {
        return target;
    }

    @Override
    public int turn() {
        return -1;
    }

    @Override
    public Outcome outcome() {
        return outcome;
    }
}
