package dev.glacierlabs.glaciertabletop.runtime.games.reversi;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;

public final class ReversiState extends TurnState {
    private final int[] cells;
    private final int last;
    private final List<Integer> flips;
    private final boolean passed;

    ReversiState(int[] cells, int turn, Outcome outcome, int last, List<Integer> flips, boolean passed) {
        super(turn, outcome);
        this.cells = cells;
        this.last = last;
        this.flips = List.copyOf(flips);
        this.passed = passed;
    }

    public int at(int cell) {
        return cells[cell];
    }

    public int lastCell() {
        return last;
    }

    public List<Integer> lastFlips() {
        return flips;
    }

    public boolean passed() {
        return passed;
    }

    public int count(int seat) {
        int total = 0;
        for (int cell : cells) {
            if (cell == seat) {
                total++;
            }
        }
        return total;
    }

    int[] cells() {
        return cells.clone();
    }
}
