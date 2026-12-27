package dev.glacierlabs.glaciertabletop.runtime.games.checkers;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

public final class CheckersState extends TurnState {
    private final int[] cells;
    private final int pendingFrom;
    private final int quiet;
    private final Move last;

    CheckersState(int[] cells, int turn, Outcome outcome, int pendingFrom, int quiet, Move last) {
        super(turn, outcome);
        this.cells = cells;
        this.pendingFrom = pendingFrom;
        this.quiet = quiet;
        this.last = last;
    }

    public int at(int cell) {
        return cells[cell];
    }

    public int pendingFrom() {
        return pendingFrom;
    }

    public Move lastMove() {
        return last;
    }

    public int pieces(int seat) {
        int total = 0;
        for (int cell : cells) {
            if (cell >= 0 && CheckersRules.owner(cell) == seat) {
                total++;
            }
        }
        return total;
    }

    int quiet() {
        return quiet;
    }

    int[] cells() {
        return cells.clone();
    }
}
