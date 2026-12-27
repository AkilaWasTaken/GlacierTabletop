package dev.glacierlabs.glaciertabletop.runtime.modules.tictactoe;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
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

public final class TicTacToeView extends GameView {
    private static final double MARK = 0.56;

    public TicTacToeView(TableText text) {
        super(text, Palette.TICTACTOE);
    }

    @Override
    public double width() {
        return 3;
    }

    @Override
    public double height() {
        return 3;
    }

    @Override
    public int sampleMoves() {
        return 2;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        LineState state = context.state();
        List<Sprite> out = new ArrayList<>();
        Boards.lines(out, "grid", 0, 0, 3, 3, 0.02, palette.accent);
        List<Integer> line = context.match().outcome().line();
        for (int cell = 0; cell < 9; cell++) {
            double x = cell % 3 + 0.5;
            double y = cell / 3 + 0.5;
            int seat = state.at(cell);
            if (seat >= 0) {
                boolean won = line.contains(cell);
                if (won) {
                    out.add(Boards.won("won" + cell, x, y, 1));
                }
                List<Sprite> mark = Boards.mark("m" + cell, x, y, MARK, seat, seatColor(seat));
                out.addAll(won ? Boards.with(mark, Sprite.Effect.PULSE) : mark);
            } else if (hovering(context, cell)) {
                int faint = Theme.blend(palette.dark, seatColor(context.viewer()), 0.45);
                out.addAll(Boards.mark("ghost", x, y, MARK, context.viewer(), faint));
            }
        }
        return out;
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (Move move : context.match().legal(context.viewer())) {
                spots.add(Boards.cell(move.to(), move.to() % 3, move.to() / 3));
            }
        }
        return spots;
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        return text.get(seat == 0 ? "crosses" : "rings");
    }
}
