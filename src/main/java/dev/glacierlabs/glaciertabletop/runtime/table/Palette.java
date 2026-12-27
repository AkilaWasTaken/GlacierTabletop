package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.Locale;

public enum Palette {
    CHESS(0x2F4526, 0xBBCD96, 0x6E9150, 0xFFFFFF, 0x20221E, 0xD3E6A4),
    CHECKERS(0x6E2418, 0xF0D9B5, 0xA9482F, 0xFFF4DF, 0x241816, 0xFFC78F),
    FOURINAROW(0x16348F, 0x2F63E6, 0x2455D6, 0xFFD43B, 0xF0443E, 0xFFD43B),
    TICTACTOE(0x0E5660, 0x1A8492, 0x12707C, 0xFFFFFF, 0xFFC857, 0x9FE8E0),
    REVERSI(0x0A4A33, 0x23A067, 0x1B8A57, 0xFFFFFF, 0x14211B, 0x93E8BB),
    BATTLESHIP(0x123A5A, 0x2F78A8, 0x1D5F8A, 0xFFFFFF, 0xFFB45C, 0x9AD8F5),
    POKER(0x5C1426, 0xFFFFFF, 0x8E2239, 0xFFFFFF, 0x7CC4FF, 0xF1C66B),
    RPS(0x8F3A0B, 0xE07B2E, 0xB8511A, 0xFFFFFF, 0xFFD36B, 0xFFCB8A),
    PIG(0x8E2F4D, 0xD9658A, 0xAF4467, 0xFFFFFF, 0xFFD36B, 0xFFC1D3),
    MEMORY(0x5C420C, 0xE3B23C, 0xA87A1C, 0xFFFFFF, 0x7FD8FF, 0xFFE08A),
    DOTSANDBOXES(0x2C4756, 0x6F94A8, 0x3A5B6D, 0xFFE066, 0x7FD8FF, 0xBFE0F0),
    MANCALA(0x57331D, 0xC98F56, 0xA66B3A, 0xFFFFFF, 0xFFCF70, 0xF2C48D);

    private static final int[] MORE_SEATS = {0xFF7BE0A3, 0xFFFFA45C, 0xFFF58BB0, 0xFFC9B6FF};

    public final int field;
    public final int light;
    public final int dark;
    public final int one;
    public final int two;
    public final int accent;

    Palette(int field, int light, int dark, int one, int two, int accent) {
        this.field = Theme.opaque(field);
        this.light = Theme.opaque(light);
        this.dark = Theme.opaque(dark);
        this.one = Theme.opaque(one);
        this.two = Theme.opaque(two);
        this.accent = Theme.opaque(accent);
    }

    public static Palette of(String game) {
        return valueOf(game.toUpperCase(Locale.ROOT));
    }

    public int seat(int seat) {
        return seat == 0 ? one : seat == 1 ? two : MORE_SEATS[(seat - 2) % MORE_SEATS.length];
    }

    public int ink() {
        return Theme.blend(field, Theme.BLACK, 0.65);
    }

    public int deep() {
        return Theme.blend(field, Theme.BLACK, 0.28);
    }

    public int raised() {
        return Theme.blend(field, Theme.WHITE, 0.14);
    }

    public int line() {
        return Theme.blend(field, Theme.WHITE, 0.22);
    }

    public int soft() {
        return Theme.blend(field, Theme.WHITE, 0.74);
    }

    public int dim() {
        return Theme.blend(field, Theme.WHITE, 0.45);
    }
}
