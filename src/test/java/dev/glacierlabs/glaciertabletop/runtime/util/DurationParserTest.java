package dev.glacierlabs.glaciertabletop.runtime.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DurationParserTest {
    @Test
    void outOfRangeWholeSecondsFallBackForNumericAndQuotedYamlValues() {
        assertEquals(7, DurationParser.seconds(4_294_967_297L, 7));
        assertEquals(7, DurationParser.seconds("4294967297", 7));
    }

    @Test
    void parsesSupportedUnits() {
        assertEquals(250L, DurationParser.milliseconds("250ms"));
        assertEquals(5_000L, DurationParser.milliseconds("5s"));
        assertEquals(120_000L, DurationParser.milliseconds("2m"));
        assertEquals(3_600_000L, DurationParser.milliseconds("1h"));
        assertEquals(86_400_000L, DurationParser.milliseconds("1d"));
    }

    @Test
    void returnsZeroForMissingOrInvalidValues() {
        assertEquals(0L, DurationParser.milliseconds(null));
        assertEquals(0L, DurationParser.milliseconds(""));
        assertEquals(0L, DurationParser.milliseconds("-5s"));
        assertEquals(0L, DurationParser.milliseconds("later"));
        assertEquals(0L, DurationParser.milliseconds("999999999999999999999d"));
    }

    @Test
    void distinguishesARealZeroFromMalformedInput() {
        assertTrue(DurationParser.parseMilliseconds("0s").isPresent());
        assertEquals(0L, DurationParser.parseMilliseconds("0s").getAsLong());
        assertFalse(DurationParser.parseMilliseconds("later").isPresent());
        assertFalse(DurationParser.parseMilliseconds("-1s").isPresent());
    }

    @Test
    void secondsAcceptsNumbersAndDurations() {
        assertEquals(3, DurationParser.seconds(3, 0));
        assertEquals(3, DurationParser.seconds("3", 0));
        assertEquals(3, DurationParser.seconds("3s", 0));
        assertEquals(2, DurationParser.seconds("1500ms", 0));
        assertEquals(120, DurationParser.seconds("2m", 0));
        assertEquals(7, DurationParser.seconds("nonsense", 7));
        assertEquals(7, DurationParser.seconds(null, 7));
    }

    @Test
    void millisAcceptsLegacySecondsAndHandlesOverflow() {
        assertEquals(3_000L, DurationParser.millis("3", 9L));
        assertEquals(250L, DurationParser.millis("250ms", 9L));
        assertEquals(9L, DurationParser.millis("9223372036854775807", 9L));
        assertEquals(7, DurationParser.seconds("2147483648", 7));
        assertEquals(Integer.MAX_VALUE, DurationParser.seconds("9223372036854775807ms", 7));
    }
}
