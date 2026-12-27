package dev.glacierlabs.glaciertabletop.runtime.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyColorsTest {
    @Test
    void hexFormattingProducesRgb() {
        String colored = LegacyColors.color("&#A0B4C8&lGlacier");
        assertFalse(colored.contains("&#"));
        assertTrue(colored.startsWith("§x§a§0§b§4§c§8"));
        assertTrue(colored.endsWith("§lGlacier"));
    }

    @Test
    void formattingKeepsConfiguredLegacyColorsAndPlainText() {
        assertEquals("§c✖ Error", LegacyColors.color("&c✖ Error"));
        assertEquals("Terms & Conditions", LegacyColors.color("Terms & Conditions"));
    }
}
