package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;

public record ViewContext(Match match, int viewer, int hover) {
    public static final int NO_HOVER = Integer.MIN_VALUE;

    @SuppressWarnings("unchecked")
    public <S extends GameState> S state() {
        return (S) match.state();
    }

    public int perspective() {
        return viewer < 0 ? 0 : viewer;
    }

    public boolean spectator() {
        return viewer < 0;
    }

    public String name(int seat) {
        return seat >= 0 && seat < match.seats().size() ? match.seats().get(seat).name() : "";
    }
}
