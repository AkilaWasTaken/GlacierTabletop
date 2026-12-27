package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class Composer {
    private static final double CURSOR_GROW = 0.03;
    private static final double CURSOR_LINE = 0.02;

    public record Heading(String title, String stake, List<ItemStack> heads) {
    }

    public enum Rematch {
        OPEN, WAITING, GONE
    }

    public record Overlay(boolean rules, boolean resignArmed, List<String> rulesLines, Rematch rematch,
                          boolean party, List<String> gains) {
        public static final Overlay NONE = new Overlay(false, false, List.of(), Rematch.OPEN, false, List.of());

        public Overlay {
            rulesLines = List.copyOf(rulesLines);
            gains = List.copyOf(gains);
        }
    }

    private Composer() {
    }

    public static Chrome.Frame compose(ViewContext context, BoardView view, Heading heading, TableText text,
                                       Overlay overlay, String notice) {
        Match match = context.match();
        int viewer = context.viewer();
        BoardFrame frame = BoardFrame.fit(view.width(), view.height());
        List<Hotspot> boardSpots = frame.placeHotspots(view.hotspots(context));
        int turn = match.state().turn();
        boolean mine = viewer >= 0 && match.acting(viewer);
        int clockSeat = turn >= 0 ? turn : mine ? viewer : firstActing(match);
        String alert = notice != null ? notice : drawOffer(context, text);
        Chrome.Result result = match.finished() ? result(context, text, overlay) : null;
        List<String> choices = new ArrayList<>();
        if (viewer >= 0 && !match.finished()) {
            for (Move move : match.choices(viewer)) {
                choices.add(view.choiceGlyph(move));
            }
        }
        Chrome.Rules rules = overlay.rules() ? new Chrome.Rules(text.get("rules.title"), overlay.rulesLines()) : null;
        Chrome.Frame chrome = Chrome.build(new Chrome.Model(heading.title(), view.palette(),
                Chrome.split(view.width(), view.height()), heading.stake(),
                players(context, view, heading), mine, match.secondsLeft(clockSeat), match.turnLength(clockSeat),
                alert != null ? alert : view.status(context), alert != null, view.side(context),
                buttons(context, text, overlay), choices, context.hover(), result, rules));
        List<Sprite> sprites = new ArrayList<>(chrome.sprites());
        for (Sprite sprite : frame.placeSprites(view.sprites(context))) {
            sprites.add(sprite.withKey("board:" + sprite.key())
                    .withLayer(Math.min(Chrome.BOARD_LAYER_CAP, sprite.layer() + Chrome.BOARD_LAYER_SHIFT)));
        }
        List<Hotspot> hotspots = new ArrayList<>(chrome.hotspots());
        if (!match.finished() && choices.isEmpty() && rules == null) {
            hotspots.addAll(boardSpots);
            if (mine) {
                cursor(context.hover(), boardSpots, sprites);
            }
        }
        return new Chrome.Frame(sprites, hotspots);
    }

    private static String drawOffer(ViewContext context, TableText text) {
        int from = context.match().drawOfferedBy();
        return context.match().finished() || from < 0 || context.match().agreedToDraw(context.viewer()) ? null
                : text.get("draw-offered", "{name}", context.name(from));
    }

    private static int firstActing(Match match) {
        for (int seat = 0; seat < match.seats().size(); seat++) {
            if (match.acting(seat)) {
                return seat;
            }
        }
        return 0;
    }

    private static List<Chrome.Player> players(ViewContext context, BoardView view, Heading heading) {
        Match match = context.match();
        List<Chrome.Player> players = new ArrayList<>();
        Outcome outcome = match.outcome();
        for (int seat = 0; seat < match.seats().size(); seat++) {
            ItemStack head = seat < heading.heads().size() ? heading.heads().get(seat) : null;
            boolean active = match.finished() ? outcome.winner() == seat && !match.voided() : match.acting(seat);
            String time = match.settings().totalSeconds() > 0 ? Chrome.time(match.totalLeft(seat)) : "";
            String note = view.seatNote(context, seat);
            players.add(new Chrome.Player(context.name(seat), view.seatColor(seat), head, note == null ? "" : note, time,
                    active, match.out(seat)));
        }
        return players;
    }

    private static List<Chrome.Button> buttons(ViewContext context, TableText text, Overlay overlay) {
        Match match = context.match();
        List<Chrome.Button> buttons = new ArrayList<>();
        buttons.add(new Chrome.Button(Hotspot.RULES, text.get(overlay.rules() ? "button.rules-close" : "button.rules"), true, false));
        if (match.finished() && !context.spectator() && !match.voided()) {
            buttons.add(new Chrome.Button(Hotspot.REMATCH,
                    text.get(switch (overlay.rematch()) {
                        case OPEN -> "button.rematch";
                        case WAITING -> "button.rematch-waiting";
                        case GONE -> "button.rematch-gone";
                    }), overlay.rematch() == Rematch.OPEN, true));
        }
        if (match.finished() || context.spectator() || match.out(context.viewer())) {
            buttons.add(new Chrome.Button(Hotspot.LEAVE, text.get("button.leave"), true, false));
            return buttons;
        }
        if (match.settings().drawOffers()) {
            boolean agreed = match.agreedToDraw(context.viewer());
            boolean offeredToMe = match.drawOfferedBy() >= 0 && !agreed;
            buttons.add(new Chrome.Button(Hotspot.DRAW, text.get(offeredToMe ? "button.draw-accept" : "button.draw"),
                    !agreed, offeredToMe));
        }
        buttons.add(new Chrome.Button(Hotspot.RESIGN,
                text.get(overlay.resignArmed() ? "button.resign-confirm" : "button.resign"), true, false));
        return buttons;
    }

    private static Chrome.Result result(ViewContext context, TableText text, Overlay overlay) {
        Match match = context.match();
        Outcome outcome = match.outcome();
        String title;
        boolean won = false;
        if (match.voided()) {
            title = text.get("banner.void");
        } else if (outcome.kind() == Outcome.Kind.DRAW) {
            title = text.get("banner.draw");
        } else if (context.spectator()) {
            title = text.get("banner.winner", "{name}", context.name(outcome.winner()));
            won = true;
        } else if (outcome.winner() == context.viewer()) {
            title = text.get("banner.win");
            won = true;
        } else {
            title = text.get("banner.lose");
        }
        return new Chrome.Result(title, text.get("reason." + outcome.reason()), won, overlay.gains(),
                overlay.party() && won && !context.spectator());
    }

    private static void cursor(int hover, List<Hotspot> spots, List<Sprite> sprites) {
        for (Hotspot spot : spots) {
            if (spot.id() != hover) {
                continue;
            }
            double w = spot.width() + CURSOR_GROW;
            double h = spot.height() + CURSOR_GROW;
            double t = CURSOR_LINE;
            double cx = spot.centerX();
            double cy = spot.centerY();
            int layer = Chrome.CURSOR_LAYER;
            sprites.add(Sprite.quad("cursor-top", cx, cy - h / 2 + t / 2, w, t, layer, Theme.WHITE));
            sprites.add(Sprite.quad("cursor-bottom", cx, cy + h / 2 - t / 2, w, t, layer, Theme.WHITE));
            sprites.add(Sprite.quad("cursor-left", cx - w / 2 + t / 2, cy, t, h, layer, Theme.WHITE));
            sprites.add(Sprite.quad("cursor-right", cx + w / 2 - t / 2, cy, t, h, layer, Theme.WHITE));
            return;
        }
    }
}
