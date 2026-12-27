package dev.glacierlabs.glaciertabletop.runtime.modules.checkers;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.checkers.CheckersRules;
import dev.glacierlabs.glaciertabletop.runtime.games.checkers.CheckersState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.PieceTracker;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.SquareBoardView;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class CheckersView extends SquareBoardView {
    public CheckersView(TableText text) {
        super(text, Palette.CHECKERS);
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        CheckersState state = context.state();
        List<Sprite> out = new ArrayList<>();
        Boards.squares(out, palette, 8, 8);
        Move last = state.lastMove();
        lastMove(out, context, last);
        int selected = selected(context);
        int[] ids = tracker.ids(state, PieceTracker.slides(last), cell -> state.at(cell) >= 0);
        for (int cell = 0; cell < 64; cell++) {
            int piece = state.at(cell);
            if (piece < 0) {
                continue;
            }
            int colour = seatColor(CheckersRules.owner(piece));
            double x = x(context, cell);
            double y = y(context, cell);
            List<Sprite> parts = new ArrayList<>(Boards.disc("pc" + ids[cell], x, y, PIECE, colour));
            if (CheckersRules.king(piece)) {
                for (Sprite part : Boards.figure("kc" + ids[cell], x, y, "♛", 0.4, seatColor(1 - CheckersRules.owner(piece)))) {
                    parts.add(part.withLayer(10));
                }
            }
            boolean lifted = cell == selected || cell == state.pendingFrom();
            out.addAll(lifted ? Boards.with(parts, Sprite.Effect.LIFT) : parts);
        }
        hints(out, context, cell -> false);
        return out;
    }

    @Override
    protected String yourMove(ViewContext context) {
        CheckersState state = context.state();
        return state.pendingFrom() >= 0 ? text.get("keep-jumping") : super.yourMove(context);
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        CheckersState state = context.state();
        return text.get("pieces", "{count}", String.valueOf(state.pieces(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"), "", text.get("forced"));
    }
}
