package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeTest {
    @Test
    void everyGameHasReadableColours() {
        for (GameModule module : GameScreens.GAMES) {
            Palette palette = Palette.of(module.getId());
            assertEquals(palette, new GameScreens(module, 2, 1).view.palette());
            readable(palette, "text", palette.field, Theme.WHITE, 7);
            readable(palette, "raised text", palette.raised(), Theme.WHITE, 4.5);
            readable(palette, "soft text", palette.field, palette.soft(), 4.5);
            readable(palette, "accent text", palette.field, palette.accent, 4.5);
            readable(palette, "notice", palette.field, Theme.GOLD, 4.5);
            readable(palette, "main button", palette.accent, palette.ink(), 7);
        }
    }

    private static void readable(Palette palette, String what, int behind, int ink, double least) {
        double a = light(behind) + 0.05;
        double b = light(ink) + 0.05;
        double contrast = Math.max(a, b) / Math.min(a, b);
        assertTrue(contrast >= least, () -> palette + " " + what + " " + contrast);
    }

    private static double light(int argb) {
        double sum = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) {
            double part = (argb >> 16 - 8 * i & 255) / 255.0;
            sum += weights[i] * (part <= 0.04045 ? part / 12.92 : Math.pow((part + 0.055) / 1.055, 2.4));
        }
        return sum;
    }
}
