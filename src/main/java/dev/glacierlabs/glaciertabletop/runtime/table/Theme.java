package dev.glacierlabs.glaciertabletop.runtime.table;

public final class Theme {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;
    public static final int GOLD = 0xFFFFD34D;
    public static final int DANGER = 0xFFD93A34;
    public static final int MARKED = 0x80FFE34D;
    public static final int CHECK = 0xB0E53935;

    public static final double WIDTH = 6.4;
    public static final double HEIGHT = 3.6;
    public static final double DISTANCE = 3.2;
    public static final double DROP = -0.3;
    public static final double EDGE = 0.2;
    public static final double HAIR = 0.009;

    private static final String DIGITS = "0123456789abcdef";

    private Theme() {
    }

    public static int opaque(int rgb) {
        return 0xFF000000 | rgb & 0xFFFFFF;
    }

    public static int blend(int from, int to, double t) {
        return 0xFF000000 | mix(from >> 16 & 255, to >> 16 & 255, t) << 16 | mix(from >> 8 & 255, to >> 8 & 255, t) << 8
                | mix(from & 255, to & 255, t);
    }

    public static String section(int argb) {
        StringBuilder code = new StringBuilder(14).append("§x");
        for (int shift = 20; shift >= 0; shift -= 4) {
            code.append('§').append(DIGITS.charAt(argb >> shift & 15));
        }
        return code.toString();
    }

    public static String bold(int argb, String text) {
        return section(argb) + "§l" + text;
    }

    private static int mix(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }
}
