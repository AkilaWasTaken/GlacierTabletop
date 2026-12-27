package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.List;

public interface BoardView {
    Palette palette();

    double width();

    double height();

    List<Sprite> sprites(ViewContext context);

    List<Hotspot> hotspots(ViewContext context);

    default int target(ViewContext context, int hotspot) {
        return hotspot;
    }

    String status(ViewContext context);

    default List<String> side(ViewContext context) {
        return List.of();
    }

    default String seatNote(ViewContext context, int seat) {
        return "";
    }

    default String choiceGlyph(Move move) {
        return String.valueOf((char) move.extra());
    }

    default double sampleWidth() {
        return width();
    }

    default int sampleMoves() {
        return 10;
    }

    default int seatColor(int seat) {
        return palette().seat(seat);
    }
}
