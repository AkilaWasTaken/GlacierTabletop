package dev.glacierlabs.glaciertabletop.runtime.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsageTextTest {
    @Test
    void languageFileUsageLosesItsColourAndSlash() {
        assertEquals("glaciernotes add <player> <text>",
                BaseCommand.usageText("&#E2E8F0/glaciernotes add <player> <text>"));
        assertEquals("glacieraltcheck <player>", BaseCommand.usageText("&f&l /glacieraltcheck <player> "));
    }

    @Test
    void plainUsageIsUnchanged() {
        assertEquals("glacierfreeze <player> [time] [reason]",
                BaseCommand.usageText("glacierfreeze <player> [time] [reason]"));
    }
}
