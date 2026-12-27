package dev.glacierlabs.glaciertabletop.runtime.games;

import java.util.List;

public record Outcome(Kind kind, int winner, List<Integer> line, String reason) {
    private static final Outcome RUNNING = new Outcome(Kind.RUNNING, -1, List.of(), "");

    public enum Kind {
        RUNNING, WIN, DRAW
    }

    public Outcome {
        line = List.copyOf(line);
    }

    public static Outcome running() {
        return RUNNING;
    }

    public static Outcome win(int winner, String reason) {
        return new Outcome(Kind.WIN, winner, List.of(), reason);
    }

    public static Outcome win(int winner, List<Integer> line, String reason) {
        return new Outcome(Kind.WIN, winner, line, reason);
    }

    public static Outcome draw(String reason) {
        return new Outcome(Kind.DRAW, -1, List.of(), reason);
    }
}
