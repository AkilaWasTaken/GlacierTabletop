package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.List;

public final class Boards {
    private static final String ROUND = "⬤";
    private static final double ROUND_PIXELS = 6.5;
    private static final double HALF_PIXEL = 0.25;
    private static final float[] TURNS = {0f, 22.5f, 45f, 67.5f};
    private static final float[] FEW_TURNS = {0f, 30f, 60f};
    private static final double SMALL = 0.4;
    private static final int RING_PARTS = 20;
    private static final double GHOST = 0.55;
    private static final int PIECE_LAYER = 8;
    private static final int[][] PIPS = {{}, {4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};
    private static final String FIGURES = "♚♛♜♝♞♟";
    private static final double[][][] SHAPES = {
            {{0, 0.43, 0.64, 0.12, 0}, {-0.07, 0.14, 0.28, 0.5, 13}, {0.07, 0.14, 0.28, 0.5, -13}, {0, -0.14, 0.6, 0.09, 0},
                    {0, -0.32, 0.1, 0.34, 0}, {0, -0.35, 0.29, 0.1, 0}},
            {{0, 0.43, 0.64, 0.12, 0}, {-0.11, 0.12, 0.24, 0.52, 13}, {0.11, 0.12, 0.24, 0.52, -13}, {0, 0.14, 0.22, 0.5, 0},
                    {-0.24, -0.18, 0.11, 0.38, 17}, {0.24, -0.18, 0.11, 0.38, -17}, {0, -0.2, 0.12, 0.4, 0},
                    {-0.3, -0.36, 0.14, 0.14, 45}, {0.3, -0.36, 0.14, 0.14, 45}, {0, -0.42, 0.14, 0.14, 45}},
            {{0, 0.43, 0.64, 0.12, 0}, {0, 0.12, 0.42, 0.54, 0}, {0, -0.19, 0.6, 0.16, 0}, {-0.23, -0.33, 0.14, 0.16, 0},
                    {0, -0.33, 0.14, 0.16, 0}, {0.23, -0.33, 0.14, 0.16, 0}},
            {{0, 0.43, 0.64, 0.12, 0}, {-0.06, 0.22, 0.24, 0.36, -13}, {0.06, 0.22, 0.24, 0.36, 13}, {0, 0.06, 0.42, 0.08, 0},
                    {0, -0.13, 0.4}, {0, -0.23, 0.28, 0.28, 45}, {0, -0.44, 0.1, 0.1, 45}, {0.07, -0.19, 0.05, 0.24, -40, 1}},
            {{0, 0.43, 0.64, 0.12, 0}, {0.02, 0.26, 0.42, 0.28, 0}, {0.11, 0.1, 0.34, 0.62, 9}, {0.02, -0.21, 0.32},
                    {-0.15, -0.1, 0.44, 0.21, 36}, {0.08, -0.38, 0.12, 0.2, -18}, {-0.04, -0.22, 0.07, 0.07, 45, 1}},
            {{0, 0.43, 0.56, 0.12, 0}, {-0.06, 0.17, 0.23, 0.46, -11}, {0.06, 0.17, 0.23, 0.46, 11}, {0, 0.0, 0.38, 0.08, 0},
                    {0, -0.18, 0.36}}};

    private Boards() {
    }

    public static void squares(List<Sprite> out, Palette palette, int columns, int rows) {
        for (int cell = 0; cell < columns * rows; cell++) {
            if ((cell / columns + cell % columns) % 2 == 0) {
                out.add(Sprite.quad("sq" + cell, cell % columns + 0.5, cell / columns + 0.5, 1, 1, 4, palette.light));
            }
        }
    }

    public static void lines(List<Sprite> out, String key, double left, double top, int columns, int rows, double thick, int colour) {
        for (int column = 1; column < columns; column++) {
            out.add(Sprite.quad(key + "-column" + column, left + column, top + rows / 2.0, thick, rows, 4, colour));
        }
        for (int row = 1; row < rows; row++) {
            out.add(Sprite.quad(key + "-row" + row, left + columns / 2.0, top + row, columns, thick, 4, colour));
        }
    }

    public static Sprite tint(String key, double x, double y, int colour) {
        return Sprite.quad(key, x, y, 1.0, 1.0, 5, colour);
    }

    public static Sprite won(String key, double x, double y, double size) {
        return Sprite.quad(key, x, y, size, size, 5, Theme.MARKED).withEffect(Sprite.Effect.PULSE);
    }

    public static List<Sprite> hint(String key, double x, double y, boolean taken, int behind) {
        return taken ? List.of(tint(key, x, y, Theme.MARKED))
                : circle(key, x, y, 0.26, 7, Theme.blend(behind, Theme.BLACK, 0.3));
    }

    public static Sprite round(String key, double x, double y, double size, int layer, int colour) {
        double scale = size / (ROUND_PIXELS * SpriteTransforms.PIXEL);
        double nudge = HALF_PIXEL * SpriteTransforms.PIXEL * scale;
        return Sprite.glyph(key, x - nudge, y - nudge, layer, Theme.section(colour) + ROUND, scale);
    }

    public static List<Sprite> circle(String key, double x, double y, double size, int layer, int colour) {
        double scale = size / (ROUND_PIXELS * SpriteTransforms.PIXEL);
        double nudge = HALF_PIXEL * SpriteTransforms.PIXEL * scale;
        float[] turns = size < SMALL ? FEW_TURNS : TURNS;
        List<Sprite> out = new ArrayList<>(turns.length);
        for (float turn : turns) {
            double angle = Math.toRadians(turn);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            out.add(Sprite.glyph(turn == 0 ? key : key + "~" + (int) turn, x - nudge * (cos + sin), y - nudge * (cos - sin), layer,
                    Theme.section(colour) + ROUND, scale).withRoll(turn));
        }
        return out;
    }

    public static List<Sprite> disc(String key, double x, double y, double size, int colour) {
        return circle(key, x, y, size, PIECE_LAYER, colour);
    }

    public static List<Sprite> ghost(String key, double x, double y, double size, int colour, int behind) {
        return circle(key, x, y, size, PIECE_LAYER, Theme.blend(behind, colour, GHOST));
    }

    public static List<Sprite> figure(String key, double x, double y, String glyph, double height, int colour) {
        double[][] shape = SHAPES[FIGURES.indexOf(glyph)];
        int detail = Theme.blend(colour, (colour >> 8 & 255) > 127 ? Theme.BLACK : Theme.WHITE, 0.55);
        List<Sprite> out = new ArrayList<>();
        for (int i = 0; i < shape.length; i++) {
            double[] part = shape[i];
            double px = x + part[0] * height;
            double py = y + part[1] * height;
            if (part.length == 3) {
                out.addAll(circle(key + "-" + i, px, py, part[2] * height, PIECE_LAYER, colour));
            } else {
                boolean cut = part.length == 6;
                out.add(Sprite.quad(key + "-" + i, px, py, part[2] * height, part[3] * height, cut ? PIECE_LAYER + 1 : PIECE_LAYER,
                        cut ? detail : colour).withRoll((float) part[4]));
            }
        }
        return out;
    }

    public static List<Sprite> cross(String key, double x, double y, double size, int colour) {
        double length = size * 1.22;
        double thick = size * 0.2;
        return List.of(Sprite.quad(key + "~", x, y, length, thick, PIECE_LAYER, colour).withRoll(45f),
                Sprite.quad(key, x, y, length, thick, PIECE_LAYER + 1, colour).withRoll(-45f));
    }

    public static List<Sprite> ring(String key, double x, double y, double size, int colour) {
        double thick = size * 0.18;
        double radius = (size - thick) / 2;
        double length = size * Math.tan(Math.PI / RING_PARTS);
        List<Sprite> out = new ArrayList<>(RING_PARTS);
        for (int i = 0; i < RING_PARTS; i++) {
            double angle = 2 * Math.PI * i / RING_PARTS;
            out.add(Sprite.quad(key + "-" + i, x + Math.sin(angle) * radius, y - Math.cos(angle) * radius, length, thick, PIECE_LAYER, colour)
                    .withRoll((float) -Math.toDegrees(angle)));
        }
        return out;
    }

    public static List<Sprite> mark(String key, double x, double y, double size, int seat, int colour) {
        return seat == 0 ? cross(key, x, y, size, colour) : ring(key, x, y, size, colour);
    }

    public static List<Sprite> with(List<Sprite> piece, Sprite.Effect effect) {
        return with(piece, effect, 0);
    }

    public static List<Sprite> with(List<Sprite> piece, Sprite.Effect effect, int delay) {
        List<Sprite> out = new ArrayList<>(piece.size());
        for (Sprite sprite : piece) {
            out.add(sprite.withEffect(effect, delay));
        }
        return out;
    }

    public static List<Sprite> die(String key, double x, double y, double size, int value, int face, int pip) {
        List<Sprite> out = new ArrayList<>();
        double corner = size * 0.24;
        out.add(Sprite.quad(key + "-wide", x, y, size, size - corner, PIECE_LAYER, face));
        out.add(Sprite.quad(key + "-tall", x, y, size - corner, size, PIECE_LAYER, face));
        for (int i = 0; i < 4; i++) {
            out.addAll(circle(key + "-corner" + i, x + (i % 2 - 0.5) * (size - corner), y + (i / 2 - 0.5) * (size - corner), corner,
                    PIECE_LAYER, face));
        }
        for (int spot : PIPS[value]) {
            out.addAll(circle(key + "-pip" + spot, x + (spot % 3 - 1) * size * 0.27, y + (spot / 3 - 1) * size * 0.27,
                    size * 0.19, PIECE_LAYER + 2, pip));
        }
        return out;
    }

    public static Hotspot cell(int id, double x, double y) {
        return new Hotspot(id, x, y, 1, 1);
    }
}
