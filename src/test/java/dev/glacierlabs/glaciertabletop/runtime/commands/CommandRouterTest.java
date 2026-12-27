package dev.glacierlabs.glaciertabletop.runtime.commands;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandRouterTest {
    private static final List<String> ALIASES = List.of("draughts", "dames");

    @Test
    void theMainNameIsShownWhenItWorks() {
        assertEquals("checkers", CommandRouter.shownLabel("checkers", ALIASES, Set.of("checkers", "draughts", "dames")::contains));
    }

    @Test
    void anAliasIsShownWhenAnotherPluginHasTheMainName() {
        assertEquals("dames", CommandRouter.shownLabel("checkers", ALIASES, Set.of("dames")::contains));
    }

    @Test
    void theMainNameStaysWhenNothingWorks() {
        assertEquals("checkers", CommandRouter.shownLabel("checkers", ALIASES, name -> false));
    }
}
