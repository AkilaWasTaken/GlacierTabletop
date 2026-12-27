package dev.glacierlabs.glaciertabletop.runtime.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleTextPluralTest {
    @Test
    void picksTheWordThatFitsTheCount() {
        assertEquals("after 1 bid", ModuleText.fill("after {bids} {bids|bid|bids}", "{bids}", "1"));
        assertEquals("after 7 bids", ModuleText.fill("after {bids} {bids|bid|bids}", "{bids}", "7"));
        assertEquals("1 lot goes up", ModuleText.fill("{lots} {lots|lot|lots} {lots|goes|go} up", "{lots}", "1"));
        assertEquals("1,000 coins", ModuleText.fill("{amount} {amount|coin|coins}", "{amount}", "1,000"));
        assertEquals("1.00 coins", ModuleText.fill("{amount} {amount|coin|coins}", "{amount}", "1.00"));
    }

    @Test
    void leavesUnknownFormsAlone() {
        assertEquals("{x|a|b} 2", ModuleText.fill("{x|a|b} {n}", "{n}", "2"));
    }
}
