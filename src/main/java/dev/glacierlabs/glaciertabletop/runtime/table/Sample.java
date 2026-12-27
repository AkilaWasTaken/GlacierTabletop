package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.List;

public record Sample(List<Sprite> sprites, double top, double width, double height) {
    private static final double READABLE = 0.2;
    private static final double ROUND = 6.5 * SpriteTransforms.PIXEL;
    private static final double LETTERS = 9 * SpriteTransforms.PIXEL * SpriteTransforms.LETTER;

    public Sample {
        sprites = List.copyOf(sprites);
    }

    static Sample of(List<Sprite> sprites, double width) {
        double top = Double.MAX_VALUE;
        double bottom = -Double.MAX_VALUE;
        for (Sprite sprite : sprites) {
            if (sprite.kind() == Sprite.Kind.QUAD && sprite.roll() == 0f) {
                top = Math.min(top, sprite.y() - sprite.height() / 2);
                bottom = Math.max(bottom, sprite.y() + sprite.height() / 2);
            } else if (sprite.kind() == Sprite.Kind.GLYPH) {
                double half = sprite.scale() * ROUND / 2;
                top = Math.min(top, sprite.y() - half);
                bottom = Math.max(bottom, sprite.y() + half);
            } else if (sprite.kind() == Sprite.Kind.TEXT) {
                top = Math.min(top, sprite.y() - sprite.scale() * LETTERS / 2);
                bottom = Math.max(bottom, sprite.y() + sprite.scale() * LETTERS / 2);
            }
        }
        return new Sample(sprites, top, width, bottom - top);
    }

    Sample with(List<Sprite> next) {
        return new Sample(next, top, width, height);
    }

    void draw(List<Sprite> out, double x, double y, double maxWidth, double maxHeight) {
        double factor = Math.min(maxWidth / width, maxHeight / height);
        BoardFrame frame = new BoardFrame(x - width / 2 * factor, y - (top + height / 2) * factor, factor);
        for (Sprite sprite : sprites) {
            if (sprite.kind() != Sprite.Kind.TEXT || sprite.scale() * factor >= READABLE) {
                out.add(frame.place(sprite).withLayer(Math.min(Chrome.BOARD_LAYER_CAP, sprite.layer() + Chrome.BOARD_LAYER_SHIFT)));
            }
        }
    }
}
