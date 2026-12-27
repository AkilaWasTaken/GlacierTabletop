package dev.glacierlabs.glaciertabletop.runtime.modules.poker;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.poker.Cards;
import dev.glacierlabs.glaciertabletop.runtime.games.poker.PokerRules;
import dev.glacierlabs.glaciertabletop.runtime.games.poker.PokerState;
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

public final class PokerView extends GameView {
    private static final double CX = WIDE / 2;
    private static final double CY = 3.2;
    private static final double LINE = 0.25;
    private static final int BLACK = Theme.opaque(0x1E1B1C);
    private static final int SOFT = Palette.POKER.soft();
    private static final int RED = Theme.opaque(0xD02F37);

    public PokerView(TableText text) {
        super(text, Palette.POKER);
    }

    @Override
    public double width() {
        return WIDE;
    }

    @Override
    public double height() {
        return TALL;
    }

    private static double[] spot(ViewContext context, int seat) {
        PokerState state = context.state();
        double angle = Math.PI / 2 + Math.floorMod(seat - context.perspective(), state.seats()) * 2 * Math.PI / state.seats();
        return new double[]{CX + Math.cos(angle) * 3.4, CY + Math.sin(angle) * 2.2};
    }

    private static void card(List<Sprite> out, String key, double x, double y, double height, int card, boolean face,
                             boolean glow, boolean dim, int delay) {
        double width = height * 0.72;
        if (glow) {
            out.add(Sprite.quad(key + "-glow", x, y, width + 0.05, height + 0.05, 5, Theme.GOLD));
        }
        if (!face) {
            out.add(Sprite.quad(key, x, y, width, height, 6, Palette.POKER.ink()));
            out.add(Sprite.glyph(key + "-mark", x, y, 8, paint(Palette.POKER.accent, "✦"), height * 2.2));
            return;
        }
        int paper = dim ? Theme.blend(Palette.POKER.dark, Theme.WHITE, 0.4) : Theme.WHITE;
        int ink = Theme.blend(Cards.red(card) ? RED : BLACK, paper, dim ? 0.4 : 0);
        String name = key + "-" + card;
        List<Sprite> parts = List.of(Sprite.quad(name, x, y, width, height, 6, paper),
                Sprite.text(name + "-rank", x, y - height * 0.21, 7, paint(ink, Cards.RANKS[Cards.rank(card)]), height * 2.4),
                Sprite.glyph(name + "-suit", x, y + height * 0.22, 7, paint(ink, Cards.SUITS[Cards.suit(card)]), height * 2.2));
        out.addAll(Boards.with(parts, Sprite.Effect.NONE, delay));
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        PokerState state = context.state();
        List<Sprite> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            double x = CX + (i - 2) * 0.86;
            if (i < state.shown()) {
                card(out, "board" + i, x, CY - 0.25, 1.08, state.board(i), true, false, false, i < 3 ? i * 3 : 0);
            } else {
                out.add(Sprite.quad("slot" + i, x, CY - 0.25, 0.78, 1.08, 5, palette.field));
            }
        }
        out.add(Sprite.text("pot", CX, CY + 0.6, 8, paint(Theme.GOLD, text.get("pot", "{chips}",
                String.valueOf(state.pot()))), 1.6));
        for (int seat = 0; seat < state.seats(); seat++) {
            seat(out, context, state, seat);
        }
        buttons(out, context, state);
        return out;
    }

    private void seat(List<Sprite> out, ViewContext context, PokerState state, int seat) {
        double[] spot = spot(context, seat);
        double x = spot[0];
        double y = spot[1];
        boolean me = seat == context.viewer();
        boolean over = state.phase() == PokerState.Phase.SHOWDOWN;
        boolean winner = over && state.won(seat) > 0;
        boolean busted = state.out(seat);
        boolean turn = state.turn() == seat;
        double line = y + 0.28;
        int ink = busted ? palette.dim() : turn || winner ? Theme.WHITE : SOFT;
        String name = paint(ink, Glyphs.fit(context.name(seat), 1.7, 0.95));
        out.add(Sprite.text("name" + seat, x, line, 9, name, 0.95));
        String result = result(state, seat, over, winner);
        String chips = !result.isEmpty() ? result : busted ? paint(palette.dim(), "left".equals(state.lastAction(seat)) ? text.get("action.left") : text.get("busted")) : paint(Theme.GOLD, state.chips(seat));
        out.add(Sprite.text("chips" + seat, x, line + LINE, 9, chips, Glyphs.shrink(chips, 1.7, 0.95)));
        String note = over || busted ? "" : note(state, seat);
        if (!note.isEmpty()) {
            out.add(Sprite.text("act" + seat, x, line + 2 * LINE, 9, note, Glyphs.shrink(note, 1.7, 0.85)));
        }
        if (turn || winner) {
            out.add(Sprite.quad("turn" + seat, x, line + (note.isEmpty() ? 1.6 : 2.6) * LINE, 1.5, 0.05, 9, winner ? Theme.GOLD : Theme.WHITE)
                    .withEffect(Sprite.Effect.PULSE));
        }
        if (state.dealer() == seat && !busted) {
            double beside = x + (x > CX + 0.1 ? -1 : 1) * (Glyphs.width(name, 0.95) / 2 + 0.2);
            out.addAll(Boards.circle("dealer", beside, line, 0.24, 9, Theme.WHITE));
            out.add(Sprite.text("dealer-mark", beside, line, 10, paint(BLACK, "D"), 0.7));
        }
        if (!busted && (me || !state.folded(seat))) {
            double tall = me ? 1.08 : 0.84;
            boolean shown = state.revealed(seat);
            for (int i = 0; i < 2; i++) {
                card(out, "hole" + state.hand() + "-" + seat + "-" + i, x + (i - 0.5) * tall * 0.78, y + 0.1 - tall / 2, tall,
                        state.hole(seat, i), me || shown, winner && shown, state.folded(seat), i * 4);
            }
        }
    }

    private String result(PokerState state, int seat, boolean over, boolean winner) {
        String hand = state.revealed(seat) ? text.get("hand." + Cards.CATEGORIES[Cards.category(state.handScore(seat))]) : "";
        if (winner) {
            return paint(Theme.GOLD, "+" + state.won(seat)) + (hand.isEmpty() ? "" : " " + paint(Theme.WHITE, hand));
        }
        return over && !hand.isEmpty() ? paint(SOFT, hand) : "";
    }

    private String note(PokerState state, int seat) {
        String action = state.lastAction(seat);
        String bet = state.bet(seat) > 0 ? paint(Theme.GOLD, state.bet(seat)) : "";
        return action == null ? bet : paint(SOFT, text.get("action." + action)) + (bet.isEmpty() ? "" : " ") + bet;
    }

    private void buttons(List<Sprite> out, ViewContext context, PokerState state) {
        if (!acting(context)) {
            return;
        }
        List<Move> legal = context.match().legal(context.viewer());
        for (int i = 0; i < legal.size(); i++) {
            Move move = legal.get(i);
            boolean main = move.to() == PokerRules.CALL || move.to() == PokerRules.DEAL;
            bar(out, i, legal.size(), move.to(), label(state, context.viewer(), move), true, context.hover() == move.to(), main);
        }
    }

    private String label(PokerState state, int seat, Move move) {
        String chips = String.valueOf(move.extra());
        return switch (move.to()) {
            case PokerRules.FOLD -> text.get("button.fold");
            case PokerRules.CALL -> state.toCall(seat) == 0 ? text.get("button.check")
                    : text.get("button.call", "{chips}", String.valueOf(move.extra() - state.bet(seat)));
            case PokerRules.RAISE_MIN -> text.get("button." + (state.currentBet() == 0 ? "bet" : "raise"), "{chips}", chips);
            case PokerRules.RAISE_HALF -> text.get("button.half", "{chips}", chips);
            case PokerRules.RAISE_POT -> text.get("button.pot", "{chips}", chips);
            case PokerRules.ALL_IN -> text.get("button.all-in", "{chips}", chips);
            default -> text.get("button.deal");
        };
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (!acting(context)) {
            return spots;
        }
        List<Move> legal = context.match().legal(context.viewer());
        for (int i = 0; i < legal.size(); i++) {
            spots.add(barSpot(i, legal.size(), legal.get(i).to()));
        }
        return spots;
    }

    @Override
    public String status(ViewContext context) {
        PokerState state = context.state();
        if (!context.match().finished() && state.phase() == PokerState.Phase.SHOWDOWN) {
            return text.get(acting(context) ? "hand-over" : "hand-wait");
        }
        return super.status(context);
    }

    @Override
    protected String yourMove(ViewContext context) {
        PokerState state = context.state();
        int toCall = state.toCall(context.viewer());
        return toCall == 0 ? text.get("your-move") : text.get("to-call", "{chips}", String.valueOf(toCall));
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        PokerState state = context.state();
        return state.out(seat) ? text.get("busted") : text.get("stack", "{chips}", String.valueOf(state.chips(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        PokerState state = context.state();
        List<String> lines = new ArrayList<>();
        lines.add(text.get("blinds", "{small}", String.valueOf(state.small()), "{big}", String.valueOf(state.big())));
        lines.add(text.get("hand-number", "{hand}", String.valueOf(state.hand())));
        int viewer = context.viewer();
        if (viewer >= 0 && !state.out(viewer) && !state.folded(viewer) && state.shown() >= 3) {
            int[] cards = new int[2 + state.shown()];
            cards[0] = state.hole(viewer, 0);
            cards[1] = state.hole(viewer, 1);
            for (int i = 0; i < state.shown(); i++) {
                cards[2 + i] = state.board(i);
            }
            lines.add("");
            lines.add(paint(Theme.WHITE, text.get("you-have", "{hand}",
                    text.get("hand." + Cards.CATEGORIES[Cards.category(Cards.best(cards))]))));
        }
        return lines;
    }
}
