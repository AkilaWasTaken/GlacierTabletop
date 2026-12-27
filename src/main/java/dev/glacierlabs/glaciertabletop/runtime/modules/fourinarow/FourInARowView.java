package dev.glacierlabs.glaciertabletop.runtime.modules.fourinarow;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.fourinarow.FourInARowRules;
import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
import dev.glacierlabs.glaciertabletop.runtime.table.Hotspot;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.Theme;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class FourInARowView extends GameView {
    private static final int C = FourInARowRules.COLUMNS;
    private static final int R = FourInARowRules.ROWS;
    private static final double HEAD = 0.8;
    private static final double SIZE = 0.8;

    public FourInARowView(TableText text) {
        super(text, Palette.FOURINAROW);
    }

    @Override
    public double width() {
        return C + 0.2;
    }

    @Override
    public double height() {
        return R + HEAD + 0.1;
    }

    private static double x(int cell) {
        return 0.1 + cell % C + 0.5;
    }

    private static double y(int cell) {
        return HEAD + cell / C + 0.5;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        LineState state = context.state();
        List<Sprite> out = new ArrayList<>();
        List<Integer> line = context.match().outcome().line();
        int column = acting(context) && context.hover() >= 0 && context.hover() < C ? context.hover() : -1;
        int landing = column < 0 ? -1 : FourInARowRules.topFree(state, column);
        for (int cell = 0; cell < C * R; cell++) {
            boolean won = line.contains(cell);
            int seat = state.at(cell);
            if (seat < 0) {
                int hole = cell == landing ? Theme.blend(palette.deep(), seatColor(context.viewer()), 0.45) : palette.deep();
                out.addAll(Boards.circle("hole" + cell, x(cell), y(cell), SIZE, 5, hole));
                continue;
            }
            if (won) {
                out.addAll(Boards.with(Boards.circle("won" + cell, x(cell), y(cell), 0.98, 5, Theme.WHITE), Sprite.Effect.PULSE));
            }
            List<Sprite> disc = Boards.disc("p" + cell, x(cell), y(cell), SIZE, seatColor(seat));
            out.addAll(cell == state.lastCell() ? Boards.with(disc, Sprite.Effect.DROP) : disc);
        }
        if (landing >= 0) {
            out.addAll(Boards.disc("held", x(column), HEAD / 2 - 0.02, 0.6, seatColor(context.viewer())));
        }
        return out;
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (Move move : context.match().legal(context.viewer())) {
                spots.add(new Hotspot(move.to(), 0.1 + move.to(), HEAD, 1, R));
            }
        }
        return spots;
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        LineState state = context.state();
        return text.get("discs", "{count}", String.valueOf(state.count(seat)));
    }
}
