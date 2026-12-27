package dev.glacierlabs.glaciertabletop.runtime.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeTextTest {
    @Test
    void relativeUsesTheLargestWholeUnit() {
        assertEquals("0s", TimeText.relative(-5));
        assertEquals("45s", TimeText.relative(45_000));
        assertEquals("12m", TimeText.relative(12 * 60_000L + 59_000));
        assertEquals("3h", TimeText.relative(3 * 3_600_000L));
        assertEquals("6d", TimeText.relative(6 * 86_400_000L));
    }

    @Test
    void durationShowsTwoUnits() {
        assertEquals("9s", TimeText.duration(9_000));
        assertEquals("4m 10s", TimeText.duration(250_000));
        assertEquals("1h 20m", TimeText.duration(80 * 60_000L));
        assertEquals("2d 5h", TimeText.duration((2 * 24 + 5) * 3_600_000L));
        assertEquals("1m", TimeText.duration(60_000));
        assertEquals("2h", TimeText.duration(2 * 3_600_000L));
        assertEquals("1d", TimeText.duration(86_400_000L));
    }
}
