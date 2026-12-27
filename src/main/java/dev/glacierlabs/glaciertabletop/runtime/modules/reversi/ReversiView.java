package dev.glacierlabs.glaciertabletop.runtime.modules.reversi;

import dev.glacierlabs.glaciertabletop.runtime.games.reversi.ReversiState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
import dev.glacierlabs.glaciertabletop.runtime.table.Hotspot;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class ReversiView extends GameView {
    private static final double DISC = 0.8;

    public ReversiView(TableText text) {
        super(text, Palette.REVERSI);
    }

    @Override
    public double width() {
        return 8;
    }

    @Override
    public double height() {
        return 8;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        ReversiState state = context.state();
        List<Sprite> out = new ArrayList<>();
        Boards.lines(out, "grid", 0, 0, 8, 8, 0.025, palette.light);
        List<Integer> flips = state.lastFlips();
        for (int cell = 0; cell < 64; cell++) {
            double x = cell % 8 + 0.5;
            double y = cell / 8 + 0.5;
            int seat = state.at(cell);
            if (seat < 0) {
                continue;
            }
            if (cell == state.lastCell()) {
                out.add(Boards.tint("last", x, y, palette.light));
            }
            List<Sprite> disc = Boards.disc("d" + cell, x, y, DISC, seatColor(seat));
            int order = flips.indexOf(cell);
            out.addAll(order >= 0 ? Boards.with(disc, Sprite.Effect.FLIP, order * 2) : disc);
        }
        if (acting(context)) {
            for (int cell : context.match().hints(context.viewer())) {
                double x = cell % 8 + 0.5;
                double y = cell / 8 + 0.5;
                if (context.hover() == cell) {
                    out.addAll(Boards.ghost("ghost", x, y, DISC, seatColor(context.viewer()), palette.dark));
                } else {
                    out.addAll(Boards.hint("h" + cell, x, y, false, palette.dark));
                }
            }
        }
        return out;
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (int cell : context.match().hints(context.viewer())) {
                spots.add(Boards.cell(cell, cell % 8, cell / 8));
            }
        }
        return spots;
    }

    @Override
    public String status(ViewContext context) {
        ReversiState state = context.state();
        if (!context.match().finished() && state.passed()) {
            return text.get("passed", "{name}", context.name(1 - state.turn()));
        }
        return super.status(context);
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        ReversiState state = context.state();
        return text.get("discs", "{count}", String.valueOf(state.count(seat)));
    }
}
