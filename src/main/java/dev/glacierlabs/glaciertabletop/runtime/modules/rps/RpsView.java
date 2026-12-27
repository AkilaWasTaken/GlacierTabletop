package dev.glacierlabs.glaciertabletop.runtime.modules.rps;

import dev.glacierlabs.glaciertabletop.runtime.games.rps.RpsState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
import dev.glacierlabs.glaciertabletop.runtime.table.Glyphs;
import dev.glacierlabs.glaciertabletop.runtime.table.Hotspot;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.Theme;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class RpsView extends GameView {
    private static final List<ItemStack> HANDS = Stream.of(Material.COBBLESTONE, Material.PAPER, Material.SHEARS)
            .map(ItemStack::new).toList();
    private static final double LEFT = WIDE / 4;
    private static final double RIGHT = WIDE * 3 / 4;
    private static final double SHOW = 4.9;
    private static final double SHOW_Y = 2.4;
    private static final double TILE = WIDE / 3;
    private static final double TILE_TALL = TALL - SHOW;
    private static final double TILE_Y = SHOW + TILE_TALL / 2;

    public RpsView(TableText text) {
        super(text, Palette.RPS);
    }

    @Override
    public double width() {
        return WIDE;
    }

    @Override
    public double height() {
        return TALL;
    }

    private static double tileX(int hand) {
        return (hand + 0.5) * TILE;
    }

    @Override
    public int sampleMoves() {
        return 2;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        RpsState state = context.state();
        List<Sprite> out = new ArrayList<>();
        int me = context.perspective();
        int them = 1 - me;
        boolean shown = state.revealed(me) >= 0 && state.revealed(them) >= 0;
        corner(out, context, "me", LEFT, me, shown);
        corner(out, context, "them", RIGHT, them, shown);
        String middle = shown ? verdict(context, state) : text.get("first-round");
        String line = paint(shown ? Theme.WHITE : palette.soft(), middle);
        out.add(Sprite.text("verdict", WIDE / 2, 0.55, 6, line, Glyphs.shrink(line, 8, 1.6)));
        out.add(Sprite.quad("middle", WIDE / 2, (SHOW + 1.1) / 2, 0.025, SHOW - 1.1, 5, palette.light));
        if (context.viewer() >= 0) {
            tiles(out, context, state);
        }
        return out;
    }

    private void corner(List<Sprite> out, ViewContext context, String key, double x, int seat, boolean shown) {
        RpsState state = context.state();
        boolean won = shown && state.lastWinner() == seat;
        if (shown) {
            Sprite hand = Sprite.item(key + "-hand" + state.round(), x, SHOW_Y, 7, HANDS.get(state.revealed(seat)), 2.2);
            out.add(won ? hand.withEffect(Sprite.Effect.PULSE) : hand);
        } else {
            out.add(Sprite.text(key + "-ask", x, SHOW_Y, 7, paint(palette.accent, "?"), 7));
        }
        for (int i = 0; i < state.target(); i++) {
            out.addAll(Boards.circle(key + "-win" + i, x + (i - (state.target() - 1) / 2.0) * 0.42, 4.2, 0.26, 6,
                    i < state.wins(seat) ? Theme.WHITE : palette.field));
        }
        if (state.picked(seat) && !context.match().finished()) {
            out.add(Sprite.text(key + "-ready", x, 4.62, 9, paint(palette.accent, text.get("they-picked")), 1.0));
        }
    }

    private String verdict(ViewContext context, RpsState state) {
        if (state.lastWinner() < 0) {
            return text.get("tie");
        }
        if (context.spectator()) {
            return text.get("round-taken", "{name}", context.name(state.lastWinner()));
        }
        return text.get(state.lastWinner() == context.viewer() ? "round-won" : "round-lost");
    }

    private void tiles(List<Sprite> out, ViewContext context, RpsState state) {
        int picked = state.visiblePick(context.viewer(), context.viewer());
        for (int hand = 0; hand < HANDS.size(); hand++) {
            boolean chosen = picked == hand;
            boolean hover = picked < 0 && hovering(context, hand);
            double x = tileX(hand);
            int idle = picked >= 0 || context.match().finished() ? palette.deep() : palette.field;
            int fill = chosen || hover ? Theme.WHITE : idle;
            out.add(Sprite.quad("tile" + hand, x, TILE_Y, TILE - 0.03, TILE_TALL, 5, fill));
            Sprite item = Sprite.item("hand" + hand, x, TILE_Y - 0.25, 7, HANDS.get(hand), 1.25);
            out.add(chosen || hover ? item.withEffect(Sprite.Effect.LIFT) : item);
            out.add(Sprite.text("name" + hand, x, TILE_Y + 0.8, 7, paint(chosen || hover ? palette.ink() : Theme.WHITE, text.get("hand." + hand)), 1.1));
        }
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (acting(context)) {
            for (int hand = 0; hand < HANDS.size(); hand++) {
                spots.add(new Hotspot(hand, tileX(hand) - TILE / 2, SHOW, TILE, TILE_TALL));
            }
        }
        return spots;
    }

    @Override
    public String status(ViewContext context) {
        if (context.spectator() || context.match().finished() || acting(context)) {
            return super.status(context);
        }
        return text.get("waiting", "{name}", context.name(1 - context.viewer()));
    }

    @Override
    protected String yourMove(ViewContext context) {
        return text.get("pick");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        RpsState state = context.state();
        return text.get("wins", "{count}", String.valueOf(state.wins(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        RpsState state = context.state();
        return List.of(text.get("round", "{round}", String.valueOf(state.round()), "{target}", String.valueOf(state.target())), "", text.get("goal"), "", text.get("beats"));
    }
}
