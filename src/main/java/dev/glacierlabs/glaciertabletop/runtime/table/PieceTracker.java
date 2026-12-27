package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

public final class PieceTracker {
    private final int[] ids;
    private GameState seen;
    private int next;

    public PieceTracker(int cells) {
        ids = new int[cells];
        Arrays.fill(ids, -1);
    }

    public synchronized int[] ids(GameState state, List<Move> slides, IntPredicate occupied) {
        if (state != seen) {
            if (seen != null) {
                for (Move slide : slides) {
                    ids[slide.to()] = ids[slide.from()];
                    ids[slide.from()] = -1;
                }
            }
            for (int cell = 0; cell < ids.length; cell++) {
                if (!occupied.test(cell)) {
                    ids[cell] = -1;
                } else if (ids[cell] < 0) {
                    ids[cell] = next++;
                }
            }
            seen = state;
        }
        return ids.clone();
    }

    public static List<Move> slides(Move last) {
        return last != null && last.from() >= 0 && last.to() >= 0 ? List.of(last) : List.of();
    }
}
