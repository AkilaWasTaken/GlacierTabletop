package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlyphsTest {
    @Test
    void widthsMatchTheThinFont() {
        assertEquals(20, Glyphs.pixels("Chess"));
        assertEquals(24, Glyphs.pixels("Dimitri"));
        assertEquals(5, Glyphs.pixels("Щ"));
        assertEquals(9, Glyphs.pixels("中"));
        assertEquals(19 * SpriteTransforms.PIXEL * SpriteTransforms.LETTER, Glyphs.width("Chess", 1), 1e-6);
    }

    @Test
    void codesTakeNoRoomAndBoldAddsHalfAPixel() {
        assertEquals(Glyphs.pixels("Chess"), Glyphs.pixels(Theme.section(Theme.GOLD) + "Chess"));
        assertEquals(Glyphs.pixels("Chess") + 2.5, Glyphs.pixels(Theme.bold(Theme.GOLD, "Chess")));
    }

    @Test
    void longTextIsCutToFit() {
        String cut = Glyphs.fit("WWWWWWWWWWWWWWWW", 0.5, 0.5);
        assertTrue(cut.endsWith("..") && Glyphs.width(cut, 0.5) <= 0.5);
        assertEquals("Eve", Glyphs.fit("Eve", 1, 0.5));
    }

    @Test
    void wrappedLinesKeepTheirColour() {
        String colour = Theme.section(Theme.GOLD);
        List<String> lines = Glyphs.wrap(colour + "one two three four five six", 0.4, 0.5);
        assertTrue(lines.size() > 1);
        for (String line : lines) {
            assertTrue(line.startsWith(colour) && Glyphs.width(line, 0.5) <= 0.4, line);
        }
    }
}
