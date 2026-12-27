package dev.glacierlabs.glaciertabletop.runtime.modules.memory;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.memory.MemoryRules;
import dev.glacierlabs.glaciertabletop.runtime.games.memory.MemoryState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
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

public final class MemoryView extends GameView {
    private static final List<ItemStack> FACES = Stream.of(Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.AMETHYST_SHARD,
            Material.PRISMARINE_CRYSTALS, Material.BLAZE_POWDER, Material.ENDER_PEARL, Material.HEART_OF_THE_SEA,
            Material.NETHER_STAR, Material.SLIME_BALL, Material.FEATHER, Material.SNOWBALL).map(ItemStack::new).toList();
    private static final double CELL_WIDTH = WIDE / MemoryRules.COLUMNS;
    private static final double CELL_HEIGHT = TALL / MemoryRules.ROWS;
    private static final double GAP = 0.05;

    public MemoryView(TableText text) {
        super(text, Palette.MEMORY);
    }

    @Override
    public double width() {
        return WIDE;
    }

    @Override
    public double height() {
        return TALL;
    }

    private static double cardX(int card) {
        return (card % MemoryRules.COLUMNS + 0.5) * CELL_WIDTH;
    }

    private static double cardY(int card) {
        return (card / MemoryRules.COLUMNS + 0.5) * CELL_HEIGHT;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        MemoryState state = context.state();
        List<Sprite> out = new ArrayList<>();
        for (int card = 0; card < state.cards(); card++) {
            double x = cardX(card);
            double y = cardY(card);
            int owner = state.owner(card);
            boolean up = state.faceUp(card);
            boolean hover = !up && hovering(context, card);
            int face = owner >= 0 ? palette.deep() : up || hover ? Theme.WHITE : palette.light;
            out.add(Sprite.quad("card" + card, x, y, CELL_WIDTH - GAP, CELL_HEIGHT - GAP, 4, face).withEffect(Sprite.Effect.FLIP));
            if (owner >= 0) {
                out.add(Sprite.quad("owner" + card, x, y + CELL_HEIGHT / 2 - GAP / 2 - 0.05, CELL_WIDTH - GAP, 0.1, 5, seatColor(owner)));
            }
            if (up) {
                out.add(Sprite.item("face" + card, x, y, 6, FACES.get(state.value(card) % FACES.size()),
                        owner >= 0 ? 0.8 : 1.1).withEffect(Sprite.Effect.NONE, 3));
            } else {
                out.add(Sprite.glyph("mark" + card, x, y, 6, paint(palette.dark, "✦"), 3));
            }
        }
        return out;
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        if (context.viewer() >= 0) {
            for (Move move : context.match().legal(context.viewer())) {
                spots.add(new Hotspot(move.to(), cardX(move.to()) - CELL_WIDTH / 2, cardY(move.to()) - CELL_HEIGHT / 2,
                        CELL_WIDTH, CELL_HEIGHT));
            }
        }
        return spots;
    }

    @Override
    protected String yourMove(ViewContext context) {
        MemoryState state = context.state();
        if (state.first() >= 0) {
            return text.get("second");
        }
        return state.streak() > 0 ? text.get("again", "{count}", String.valueOf(state.streak())) : text.get("your-move");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        MemoryState state = context.state();
        return text.get("pairs", "{count}", String.valueOf(state.score(seat)));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"), "", text.get("tip"));
    }
}
