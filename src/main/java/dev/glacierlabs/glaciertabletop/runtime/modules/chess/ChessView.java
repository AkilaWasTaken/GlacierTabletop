package dev.glacierlabs.glaciertabletop.runtime.modules.chess;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessRules;
import dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.SquareBoardView;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.Theme;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class ChessView extends SquareBoardView {
    private static final int LISTED_MOVES = 4;
    private static final String ORDER = "kqrbnp";
    private static final int[] WORTH = {0, 9, 5, 3, 3, 1};

    public ChessView(TableText text) {
        super(text, Palette.CHESS);
    }

    static String glyph(char piece) {
        return switch (Character.toLowerCase(piece)) {
            case 'k' -> "♚";
            case 'q' -> "♛";
            case 'r' -> "♜";
            case 'b' -> "♝";
            case 'n' -> "♞";
            default -> "♟";
        };
    }

    private static int kind(char piece) {
        return ORDER.indexOf(Character.toLowerCase(piece));
    }

    private static List<Move> slides(ChessState state) {
        Move last = state.lastMove();
        if (last == null || last.from() < 0) {
            return List.of();
        }
        boolean castled = Character.toLowerCase(state.at(last.to())) == 'k' && Math.abs(last.to() - last.from()) == 2;
        if (!castled) {
            return List.of(last);
        }
        int row = last.to() / 8 * 8;
        return last.to() > last.from() ? List.of(last, Move.of(row + 7, row + 5)) : List.of(last, Move.of(row, row + 3));
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        ChessState state = context.state();
        List<Sprite> out = new ArrayList<>();
        Boards.squares(out, palette, 8, 8);
        for (int i = 0; i < 8; i++) {
            int rank = i * 8 + (context.perspective() == 1 ? 7 : 0);
            int file = (context.perspective() == 1 ? 0 : 56) + i;
            label(out, context, "rank" + i, rank, -0.39, -0.36, String.valueOf(8 - i));
            label(out, context, "file" + i, file, 0.4, 0.37, String.valueOf((char) ('a' + i)));
        }
        lastMove(out, context, state.lastMove());
        if (state.inCheck()) {
            int king = state.king(state.sideToMove());
            out.add(Boards.tint("check", x(context, king), y(context, king), Theme.CHECK).withEffect(Sprite.Effect.PULSE));
        }
        int selected = selected(context);
        int[] ids = tracker.ids(state, slides(state), cell -> state.at(cell) != '.');
        for (int cell = 0; cell < 64; cell++) {
            char piece = state.at(cell);
            if (piece == '.') {
                continue;
            }
            int colour = seatColor(ChessRules.white(piece) ? 0 : 1);
            List<Sprite> figure = Boards.figure("pc" + ids[cell], x(context, cell), y(context, cell), glyph(piece), 0.8, colour);
            out.addAll(cell == selected ? Boards.with(figure, Sprite.Effect.LIFT) : figure);
        }
        hints(out, context, cell -> state.at(cell) != '.');
        return out;
    }

    private void label(List<Sprite> out, ViewContext context, String key, int cell, double dx, double dy, String label) {
        int ink = square(cell) == palette.dark ? palette.light : palette.dark;
        out.add(Sprite.text(key, x(context, cell) + dx, y(context, cell) + dy, 6,
                Theme.section(ink) + label, 0.8));
    }

    @Override
    public String choiceGlyph(Move move) {
        return glyph((char) move.extra());
    }

    @Override
    public String status(ViewContext context) {
        ChessState state = context.state();
        String status = super.status(context);
        return state.inCheck() && !context.match().finished() ? text.get("check") + " " + status : status;
    }

    @Override
    protected String yourMove(ViewContext context) {
        return context.match().choices(context.viewer()).isEmpty() ? super.yourMove(context) : text.get("promote");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        ChessState state = context.state();
        int lead = 0;
        for (int cell = 0; cell < 64; cell++) {
            char piece = state.at(cell);
            if (piece != '.') {
                lead += ChessRules.white(piece) == (seat == 0) ? WORTH[kind(piece)] : -WORTH[kind(piece)];
            }
        }
        String side = text.get(seat == 0 ? "white" : "black");
        return lead > 0 ? side + "  " + paint(Theme.WHITE, "+" + lead) : side;
    }

    @Override
    public List<String> side(ViewContext context) {
        ChessState state = context.state();
        List<String> history = state.history();
        if (history.isEmpty()) {
            return List.of(text.get("goal"));
        }
        List<String> lines = new ArrayList<>();
        int first = Math.max(0, (history.size() + 1) / 2 - LISTED_MOVES);
        for (int move = first; move * 2 < history.size(); move++) {
            String black = move * 2 + 1 < history.size() ? history.get(move * 2 + 1) : "";
            lines.add(paint(palette.dim(), move + 1 + ".") + " " + paint(Theme.WHITE, history.get(move * 2)) + "  "
                    + paint(palette.soft(), black));
        }
        return lines;
    }
}
