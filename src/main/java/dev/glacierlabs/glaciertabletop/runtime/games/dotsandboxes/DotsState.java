package dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;

public final class DotsState extends TurnState {
    private final int[] edges;
    private final int[] boxes;
    private final int lastEdge;
    private final List<Integer> claimed;

    DotsState(int[] edges, int[] boxes, int turn, Outcome outcome, int lastEdge, List<Integer> claimed) {
        super(turn, outcome);
        this.edges = edges;
        this.boxes = boxes;
        this.lastEdge = lastEdge;
        this.claimed = List.copyOf(claimed);
    }

    public int edge(int id) {
        return edges[id];
    }

    public int box(int id) {
        return boxes[id];
    }

    public int score(int seat) {
        int total = 0;
        for (int owner : boxes) {
            if (owner == seat) {
                total++;
            }
        }
        return total;
    }

    public int lastEdge() {
        return lastEdge;
    }

    public List<Integer> claimed() {
        return claimed;
    }

    int[] edges() {
        return edges.clone();
    }

    int[] boxes() {
        return boxes.clone();
    }
}
