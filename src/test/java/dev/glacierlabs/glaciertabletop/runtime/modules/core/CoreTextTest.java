package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoreTextTest {
    private static final String TEMPLATE = "Started {count} {count|module|modules}.";

    @Test
    void pluralUsesSingularForOne() {
        assertEquals("Started 1 module.", CoreText.fill(TEMPLATE, "{count}", "1"));
    }

    @Test
    void pluralUsesPluralForOtherCounts() {
        assertEquals("Started 0 modules.", CoreText.fill(TEMPLATE, "{count}", "0"));
        assertEquals("Started 12 modules.", CoreText.fill(TEMPLATE, "{count}", "12"));
    }

    @Test
    void pluralWithoutValueIsLeftAlone() {
        assertEquals("{count|module|modules}", CoreText.fill("{count|module|modules}", "{other}", "1"));
    }
}
