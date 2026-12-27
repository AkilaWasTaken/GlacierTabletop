package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public record Sprite(String key, Kind kind, double x, double y, double width, double height, int layer, String text,
                     int color, double scale, ItemStack item, float roll, Effect effect, int delay) {

    public enum Kind {
        QUAD, TEXT, GLYPH, ITEM
    }

    public enum Effect {
        NONE, PULSE, SPIN, FLIP, DROP, LIFT, SNAP, GLIDE
    }

    public static Sprite quad(String key, double x, double y, double width, double height, int layer, int argb) {
        return new Sprite(key, Kind.QUAD, x, y, width, height, layer, "", argb, 1.0, null, 0f, Effect.NONE, 0);
    }

    public static Sprite text(String key, double x, double y, int layer, String text, double scale) {
        return new Sprite(key, Kind.TEXT, x, y, 0, 0, layer, text, 0, scale, null, 0f, Effect.NONE, 0);
    }

    public static Sprite left(String key, double x, double y, int layer, String text, double scale) {
        return text(key, x + Glyphs.width(text, scale) / 2, y, layer, text, scale);
    }

    public static Sprite right(String key, double x, double y, int layer, String text, double scale) {
        return text(key, x - Glyphs.width(text, scale) / 2, y, layer, text, scale);
    }

    public static Sprite glyph(String key, double x, double y, int layer, String text, double scale) {
        return new Sprite(key, Kind.GLYPH, x, y, 0, 0, layer, text, 0, scale, null, 0f, Effect.NONE, 0);
    }

    public static Sprite item(String key, double x, double y, int layer, ItemStack item, double scale) {
        return new Sprite(key, Kind.ITEM, x, y, 0, 0, layer, "", 0, scale, item, 0f, Effect.NONE, 0);
    }

    public Sprite withKey(String next) {
        return new Sprite(next, kind, x, y, width, height, layer, text, color, scale, item, roll, effect, delay);
    }

    public Sprite withEffect(Effect next) {
        return withEffect(next, delay);
    }

    public Sprite withEffect(Effect next, int ticks) {
        return new Sprite(key, kind, x, y, width, height, layer, text, color, scale, item, roll, next, ticks);
    }

    public Sprite withLayer(int next) {
        return new Sprite(key, kind, x, y, width, height, next, text, color, scale, item, roll, effect, delay);
    }

    public Sprite withRoll(float degrees) {
        return new Sprite(key, kind, x, y, width, height, layer, text, color, scale, item, degrees, effect, delay);
    }

    public Sprite withSize(double nextWidth, double nextHeight) {
        return new Sprite(key, kind, x, y, nextWidth, nextHeight, layer, text, color, scale, item, roll, effect, delay);
    }

    public Sprite at(double nextX, double nextY) {
        return new Sprite(key, kind, nextX, nextY, width, height, layer, text, color, scale, item, roll, effect, delay);
    }

    boolean samePlace(Sprite other) {
        return x == other.x && y == other.y && width == other.width && height == other.height
                && layer == other.layer && scale == other.scale && roll == other.roll
                && (effect == Effect.LIFT) == (other.effect == Effect.LIFT);
    }

    boolean sameStyle(Sprite other) {
        return text.equals(other.text) && color == other.color && Objects.equals(item, other.item);
    }

    boolean plays() {
        return effect == Effect.PULSE || effect == Effect.SPIN;
    }
}
