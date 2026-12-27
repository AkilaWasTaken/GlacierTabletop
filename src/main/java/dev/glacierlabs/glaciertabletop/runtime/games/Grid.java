package dev.glacierlabs.glaciertabletop.runtime.games;

import java.util.ArrayList;
import java.util.List;

public final class Grid {
    private Grid() {
    }

    public static List<Integer> line(int[] cells, int columns, int rows, int length, int origin) {
        int owner = cells[origin];
        if (owner < 0) {
            return List.of();
        }
        int row = origin / columns;
        int column = origin % columns;
        int[][] directions = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        for (int[] direction : directions) {
            List<Integer> found = new ArrayList<>();
            int startRow = row;
            int startColumn = column;
            while (inside(startRow - direction[0], startColumn - direction[1], columns, rows)
                    && cells[(startRow - direction[0]) * columns + startColumn - direction[1]] == owner) {
                startRow -= direction[0];
                startColumn -= direction[1];
            }
            int r = startRow;
            int c = startColumn;
            while (inside(r, c, columns, rows) && cells[r * columns + c] == owner) {
                found.add(r * columns + c);
                r += direction[0];
                c += direction[1];
            }
            if (found.size() >= length) {
                return found;
            }
        }
        return List.of();
    }

    public static boolean inside(int row, int column, int columns, int rows) {
        return row >= 0 && column >= 0 && row < rows && column < columns;
    }
}
