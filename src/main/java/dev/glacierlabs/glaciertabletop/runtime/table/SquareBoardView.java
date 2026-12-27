package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

public abstract class SquareBoardView extends GameView {
    protected static final double PIECE = 0.8;
    protected final PieceTracker tracker = new PieceTracker(64);

    protected SquareBoardView(TableText text, Palette palette) {
        super(text, palette);
    }

    @Override
    public double width() {
        return 8;
    }

    @Override
    public double height() {
        return 8;
    }

    protected static double x(ViewContext context, int cell) {
        return (context.perspective() == 1 ? 7 - cell % 8 : cell % 8) + 0.5;
    }

    protected static double y(ViewContext context, int cell) {
        return (context.perspective() == 1 ? 7 - cell / 8 : cell / 8) + 0.5;
    }

    protected int square(int cell) {
        return (cell / 8 + cell % 8) % 2 == 1 ? palette.dark : palette.light;
    }

    protected static void lastMove(List<Sprite> out, ViewContext context, Move last) {
        if (last != null && last.from() >= 0) {
            out.add(Boards.tint("last-from", x(context, last.from()), y(context, last.from()), Theme.MARKED));
            out.add(Boards.tint("last-to", x(context, last.to()), y(context, last.to()), Theme.MARKED));
        }
    }

    protected static int selected(ViewContext context) {
        return context.viewer() >= 0 ? context.match().selected(context.viewer()) : -1;
    }

    protected void hints(List<Sprite> out, ViewContext context, IntPredicate taken) {
        if (!acting(context)) {
            return;
        }
        for (int cell : context.match().hints(context.viewer())) {
            out.addAll(Boards.hint("h" + cell, x(context, cell), y(context, cell), taken.test(cell), square(cell)));
        }
        int from = selected(context);
        if (from >= 0) {
            out.add(Boards.tint("from", x(context, from), y(context, from), Theme.MARKED));
        }
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() < 0) {
            return spots;
        }
        Set<Integer> cells = new LinkedHashSet<>(context.match().sources(context.viewer()));
        cells.addAll(context.match().hints(context.viewer()));
        for (int cell : cells) {
            spots.add(Boards.cell(cell, x(context, cell) - 0.5, y(context, cell) - 0.5));
        }
        return spots;
    }

    @Override
    protected String yourMove(ViewContext context) {
        return text.get(selected(context) >= 0 ? "pick-target" : "your-move");
    }
}
