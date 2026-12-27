package dev.glacierlabs.glaciertabletop.runtime.modules.pig;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigRules;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
import dev.glacierlabs.glaciertabletop.runtime.table.Glyphs;
import dev.glacierlabs.glaciertabletop.runtime.table.Hotspot;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.Theme;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class PigView extends GameView {
    private static final double DIE_X = 2.15;
    private static final double DIE_Y = 2.5;
    private static final double TRACK = 4.3;
    private static final double TRACK_WIDTH = 4.0;
    private static final double TRACKS = 6.0;

    public PigView(TableText text) {
        super(text, Palette.PIG);
    }

    @Override
    public double width() {
        return WIDE;
    }

    @Override
    public double height() {
        return TALL;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        PigState state = context.state();
        List<Sprite> out = new ArrayList<>();
        die(out, context, state);
        double step = TRACKS / state.seats();
        for (int seat = 0; seat < state.seats(); seat++) {
            track(out, context, state, seat, 0.35 + (seat + 0.5) * step);
        }
        if (acting(context)) {
            bar(out, 0, 2, PigRules.ROLL, text.get("roll"), true, context.hover() == PigRules.ROLL, true);
            bar(out, 1, 2, PigRules.HOLD, text.get("hold", "{points}", String.valueOf(state.pot())), state.pot() > 0,
                    context.hover() == PigRules.HOLD, false);
        }
        return out;
    }

    private void die(List<Sprite> out, ViewContext context, PigState state) {
        boolean bust = state.busted() >= 0;
        if (state.rolls() == 0) {
            out.addAll(Boards.die("die", DIE_X, DIE_Y, 2.5, 0, palette.light, palette.ink()));
            out.add(Sprite.text("die-ask", DIE_X, DIE_Y, 10, paint(Theme.WHITE, "?"), 6));
        } else {
            out.addAll(Boards.with(Boards.die("die" + state.rolls(), DIE_X, DIE_Y, 2.5, state.lastRoll(),
                    Theme.WHITE, bust ? Theme.DANGER : palette.ink()), Sprite.Effect.DROP));
        }
        String label = bust ? text.get("bust", "{name}", context.name(state.busted()))
                : text.get("pot", "{points}", String.valueOf(state.pot()));
        String shown = paint(bust ? Theme.GOLD : Theme.WHITE, label);
        out.add(Sprite.text("pot", DIE_X, 4.7, 8, shown, Glyphs.shrink(shown, 3.6, 1.7)));
    }

    private void track(List<Sprite> out, ViewContext context, PigState state, int seat, double y) {
        boolean turn = state.turn() == seat;
        double fill = Math.min(1.0, state.score(seat) / (double) state.target());
        double risk = turn ? Math.min(1.0 - fill, state.pot() / (double) state.target()) : 0;
        double thick = 0.14;
        double bar = y + 0.24;
        out.add(Sprite.quad("track" + seat, TRACK + TRACK_WIDTH / 2, bar, TRACK_WIDTH, 0.03, 4, palette.light));
        if (fill > 0) {
            out.add(Sprite.quad("fill" + seat, TRACK + TRACK_WIDTH * fill / 2, bar, TRACK_WIDTH * fill, thick, 5,
                    state.out(seat) ? palette.dim() : seatColor(seat)));
        }
        if (risk > 0) {
            out.add(Sprite.quad("risk" + seat, TRACK + TRACK_WIDTH * (fill + risk / 2), bar, TRACK_WIDTH * risk, thick, 5,
                    Theme.blend(palette.dark, seatColor(seat), 0.5)));
        }
        int ink = state.out(seat) ? palette.dim() : turn ? Theme.WHITE : palette.soft();
        out.add(Sprite.left("name" + seat, TRACK, y - 0.08, 8, paint(ink, Glyphs.fit(context.name(seat), TRACK_WIDTH - 0.9, 1.0)), 1.0));
        out.add(Sprite.right("score" + seat, TRACK + TRACK_WIDTH, y - 0.12, 8, paint(ink, state.score(seat)), 1.5));
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (Move move : context.match().legal(context.viewer())) {
                spots.add(barSpot(move.to() == PigRules.ROLL ? 0 : 1, 2, move.to()));
            }
        }
        return spots;
    }

    @Override
    protected String yourMove(ViewContext context) {
        PigState state = context.state();
        return state.pot() == 0 ? text.get("your-move") : text.get("risk", "{points}", String.valueOf(state.pot()));
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        PigState state = context.state();
        return state.out(seat) ? text.get("left") : text.get("points", "{points}", String.valueOf(state.score(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        PigState state = context.state();
        return List.of(text.get("target", "{points}", String.valueOf(state.target())), "", text.get("tip"));
    }
}
