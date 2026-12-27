package dev.glacierlabs.glaciertabletop.runtime.games;

public record Move(String kind, int from, int to, int extra) {
    public static final String PLACE = "place";
    public static final String MOVE = "move";

    public static Move at(int cell) {
        return new Move(PLACE, -1, cell, 0);
    }

    public static Move of(int from, int to) {
        return new Move(MOVE, from, to, 0);
    }

    public static Move button(String kind, int cell) {
        return new Move(kind, -1, cell, 0);
    }
}
