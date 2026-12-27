package dev.glacierlabs.glaciertabletop.runtime.games;

import java.util.Arrays;
import java.util.List;

public final class LineState extends TurnState {
    private final int columns;
    private final int length;
    private final int[] cells;
    private final int last;

    private LineState(int columns, int length, int[] cells, int turn, Outcome outcome, int last) {
        super(turn, outcome);
        this.columns = columns;
        this.length = length;
        this.cells = cells;
        this.last = last;
    }

    public static LineState empty(int columns, int rows, int length) {
        int[] cells = new int[columns * rows];
        Arrays.fill(cells, -1);
        return new LineState(columns, length, cells, 0, Outcome.running(), -1);
    }

    public int at(int cell) {
        return cells[cell];
    }

    public int size() {
        return cells.length;
    }

    public int lastCell() {
        return last;
    }

    public int count(int seat) {
        return (int) Arrays.stream(cells).filter(cell -> cell == seat).count();
    }

    public List<Integer> line(int cell, int seat, int wanted) {
        int[] next = cells.clone();
        next[cell] = seat;
        return Grid.line(next, columns, cells.length / columns, wanted, cell);
    }

    public LineState place(int cell, int seat) {
        List<Integer> line = line(cell, seat, length);
        int[] next = cells.clone();
        next[cell] = seat;
        Outcome outcome = !line.isEmpty() ? Outcome.win(seat, line, "line")
                : Arrays.stream(next).allMatch(owner -> owner >= 0) ? Outcome.draw("full") : Outcome.running();
        return new LineState(columns, length, next, 1 - seat, outcome, cell);
    }
}
