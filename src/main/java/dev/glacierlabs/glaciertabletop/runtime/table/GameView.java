package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.List;

public abstract class GameView implements BoardView {
    protected static final double WIDE = 8.8;
    protected static final double TALL = 7.2;
    private static final double BAR = 0.1;
    protected final TableText text;
    protected final Palette palette;

    protected GameView(TableText text, Palette palette) {
        this.text = text;
        this.palette = palette;
    }

    @Override
    public Palette palette() {
        return palette;
    }

    protected static boolean acting(ViewContext context) {
        return context.viewer() >= 0 && !context.match().finished() && context.match().acting(context.viewer());
    }

    protected static boolean hovering(ViewContext context, int spot) {
        return acting(context) && context.hover() == spot;
    }

    protected static String paint(int colour, Object value) {
        return Theme.section(colour) + value;
    }

    protected void bar(List<Sprite> out, int index, int count, int id, String label, boolean enabled, boolean hover, boolean main) {
        double width = width() / count;
        double height = height() * BAR;
        double x = (index + 0.5) * width;
        int fill = !enabled ? palette.deep() : hover ? Theme.WHITE : main ? palette.accent : palette.field;
        int ink = !enabled ? palette.dim() : hover || main ? palette.ink() : Theme.WHITE;
        out.add(Sprite.quad("bar" + id, x, height() - height / 2, width - width() * 0.003, height, 9, fill));
        out.add(Sprite.text("bar-text" + id, x, height() - height / 2, 11, paint(ink, label), Glyphs.shrink(label, width * 0.9, height * 1.6)));
    }

    protected Hotspot barSpot(int index, int count, int id) {
        return new Hotspot(id, index * width() / count, height() * (1 - BAR), width() / count, height() * BAR);
    }

    protected String yourMove(ViewContext context) {
        return text.get("your-move");
    }

    @Override
    public String status(ViewContext context) {
        if (context.match().finished()) {
            return "";
        }
        if (context.spectator()) {
            return text.get("watching");
        }
        int turn = context.match().state().turn();
        return acting(context) ? yourMove(context) : text.get("waiting", "{name}", context.name(turn));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"));
    }
}
