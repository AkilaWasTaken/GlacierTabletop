package dev.glacierlabs.glaciertabletop.runtime.modules.mancala;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.mancala.MancalaRules;
import dev.glacierlabs.glaciertabletop.runtime.games.mancala.MancalaState;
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
import java.util.Set;

public final class MancalaView extends GameView {
    private static final double[][] SCATTER = {{0, 0}, {-0.21, -0.12}, {0.21, 0.12}, {0.21, -0.12}, {-0.21, 0.12},
            {0, -0.24}, {0, 0.24}, {-0.13, -0.29}, {0.13, 0.29}, {-0.3, 0}, {0.3, 0}, {0.14, -0.29}, {-0.14, 0.29}};
    private static final int[] SEEDS = {0xFFF2B632, 0xFFF7F1E6, 0xFF4FB3BF, 0xFFE4573D};
    private static final double MIDDLE = TALL / 2;
    private static final double PIT = 0.98;
    private static final double STORE = 1.16;
    private static final double REACH = 1.35;
    private static final int STORE_SEEDS = 27;

    public MancalaView(TableText text) {
        super(text, Palette.MANCALA);
    }

    @Override
    public double width() {
        return WIDE;
    }

    @Override
    public double height() {
        return TALL;
    }

    private static boolean bottom(ViewContext context, int pit) {
        return MancalaRules.owner(pit) == context.perspective();
    }

    private static boolean store(int pit) {
        return pit == MancalaRules.store(0) || pit == MancalaRules.store(1);
    }

    private static double pitX(ViewContext context, int pit) {
        if (store(pit)) {
            return bottom(context, pit) ? WIDE - 0.8 : 0.8;
        }
        int index = pit % (MancalaRules.PITS + 1);
        return bottom(context, pit) ? 1.95 + index * 0.98 : WIDE - 1.95 - index * 0.98;
    }

    private static double pitY(ViewContext context, int pit) {
        return bottom(context, pit) ? MIDDLE + 0.85 : MIDDLE - 0.85;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        MancalaState state = context.state();
        List<Sprite> out = new ArrayList<>();
        Set<Integer> legal = context.viewer() >= 0 ? context.match().hints(context.viewer()) : Set.of();
        for (int pit = 0; pit < MancalaRules.TOTAL; pit++) {
            int order = Math.max(0, state.sown().indexOf(pit));
            if (store(pit)) {
                store(out, context, state, pit, order);
            } else {
                pit(out, context, state, pit, order, legal.contains(pit));
            }
        }
        return out;
    }

    private void store(List<Sprite> out, ViewContext context, MancalaState state, int pit, int order) {
        double x = pitX(context, pit);
        out.addAll(Boards.circle("store-top" + pit, x, MIDDLE - REACH, STORE, 4, palette.field));
        out.addAll(Boards.circle("store-end" + pit, x, MIDDLE + REACH, STORE, 4, palette.field));
        out.add(Sprite.quad("store" + pit, x, MIDDLE, STORE, 2 * REACH, 4, palette.field));
        int seeds = state.seeds(pit);
        for (int seed = 0; seed < Math.min(seeds, STORE_SEEDS); seed++) {
            out.add(seed("seed" + pit + "-" + seed, x + (seed % 3 - 1) * 0.27, MIDDLE + REACH + 0.2 - seed / 3 * 0.27, seed, order));
        }
        out.add(Sprite.text("count" + pit, x, MIDDLE - REACH, 8, paint(Theme.WHITE, seeds), 2.6));
    }

    private void pit(List<Sprite> out, ViewContext context, MancalaState state, int pit, int order, boolean legal) {
        double x = pitX(context, pit);
        double y = pitY(context, pit);
        boolean hover = legal && hovering(context, pit);
        if (legal) {
            out.addAll(Boards.circle("rim" + pit, x, y, PIT, 4, hover ? Theme.WHITE : palette.accent));
        }
        out.addAll(Boards.circle("pit" + pit, x, y, PIT - 0.1, 5, palette.field));
        int seeds = state.seeds(pit);
        for (int seed = 0; seed < Math.min(seeds, SCATTER.length); seed++) {
            out.add(seed("seed" + pit + "-" + seed, x + SCATTER[seed][0], y + SCATTER[seed][1], seed, order));
        }
        out.add(Sprite.text("count" + pit, x, y + (bottom(context, pit) ? 0.76 : -0.76), 8,
                paint(seeds == 0 ? palette.light : Theme.WHITE, seeds), 1.5));
    }

    private static Sprite seed(String key, double x, double y, int index, int order) {
        return Boards.round(key, x, y, 0.23, 6, SEEDS[index % SEEDS.length]).withEffect(Sprite.Effect.NONE, order * 2);
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (Move move : context.match().legal(context.viewer())) {
                spots.add(Boards.cell(move.to(), pitX(context, move.to()) - 0.5, pitY(context, move.to()) - 0.5));
            }
        }
        return spots;
    }

    @Override
    public String status(ViewContext context) {
        MancalaState state = context.state();
        if (!context.match().finished() && state.captured() > 0) {
            return text.get("captured", "{count}", String.valueOf(state.captured())) + ". " + super.status(context);
        }
        return super.status(context);
    }

    @Override
    protected String yourMove(ViewContext context) {
        MancalaState state = context.state();
        return text.get(state.extraTurn() ? "again" : "your-move");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        MancalaState state = context.state();
        return text.get("stored", "{count}", String.valueOf(state.store(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"), "", text.get("tip"));
    }
}
