package dev.glacierlabs.glaciertabletop.runtime.modules.dotsandboxes;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes.DotsRules;
import dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes.DotsState;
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

public final class DotsView extends GameView {
    private static final int N = DotsRules.N;
    private static final double MARGIN = 0.32;
    private static final double THICK = 0.1;

    public DotsView(TableText text) {
        super(text, Palette.DOTSANDBOXES);
    }

    @Override
    public double width() {
        return N + 2 * MARGIN;
    }

    @Override
    public double height() {
        return N + 2 * MARGIN;
    }

    private static double[] centre(int edge) {
        if (DotsRules.horizontal(edge)) {
            return new double[]{MARGIN + edge % N + 0.5, MARGIN + edge / N};
        }
        int id = edge - DotsRules.HORIZONTAL;
        return new double[]{MARGIN + id % (N + 1), MARGIN + id / (N + 1) + 0.5};
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        DotsState state = context.state();
        List<Sprite> out = new ArrayList<>();
        for (int box = 0; box < N * N; box++) {
            int owner = state.box(box);
            if (owner < 0) {
                continue;
            }
            double x = MARGIN + box % N + 0.5;
            double y = MARGIN + box / N + 0.5;
            int tile = Theme.blend(palette.dark, seatColor(owner), 0.6);
            Sprite fill = Sprite.quad("box" + box, x, y, 1, 1, 4, tile);
            out.add(state.claimed().contains(box) ? fill.withEffect(Sprite.Effect.PULSE) : fill);
        }
        for (int edge = 0; edge < DotsRules.EDGES; edge++) {
            double[] at = centre(edge);
            boolean flat = DotsRules.horizontal(edge);
            int owner = state.edge(edge);
            boolean hover = owner < 0 && hovering(context, edge);
            int colour = owner >= 0 ? seatColor(owner)
                    : hover ? Theme.blend(palette.light, seatColor(context.viewer()), 0.6) : palette.light;
            double thick = owner >= 0 || hover ? THICK : 0.025;
            Sprite line = Sprite.quad("e" + edge, at[0], at[1], flat ? 1 : thick, flat ? thick : 1, 6, colour);
            out.add(edge == state.lastEdge() ? line.withEffect(Sprite.Effect.PULSE) : line);
        }
        for (int dot = 0; dot < (N + 1) * (N + 1); dot++) {
            out.addAll(Boards.circle("dot" + dot, MARGIN + dot % (N + 1), MARGIN + dot / (N + 1), 0.17, 7, Theme.WHITE));
        }
        return out;
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() < 0) {
            return spots;
        }
        for (Move move : context.match().legal(context.viewer())) {
            double[] at = centre(move.to());
            boolean flat = DotsRules.horizontal(move.to());
            double w = flat ? 0.8 : 0.4;
            double h = flat ? 0.4 : 0.8;
            spots.add(new Hotspot(move.to(), at[0] - w / 2, at[1] - h / 2, w, h));
        }
        return spots;
    }

    @Override
    protected String yourMove(ViewContext context) {
        DotsState state = context.state();
        return text.get(state.claimed().isEmpty() ? "your-move" : "again");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        DotsState state = context.state();
        return text.get("boxes", "{count}", String.valueOf(state.score(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"), "", text.get("tip"));
    }
}
