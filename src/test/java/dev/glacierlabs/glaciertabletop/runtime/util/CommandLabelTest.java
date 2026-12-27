package dev.glacierlabs.glaciertabletop.runtime.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandLabelTest {
    @BeforeEach
    void forgetLabels() {
        CommandLabel.reset();
    }

    @Test
    void usageShowsTheAliasThatWasTyped() {
        assertEquals("&f/freeze <player> [time]",
                CommandLabel.with("glacierfreeze", "freeze", () -> CommandLabel.localize("&f/glacierfreeze <player> [time]")));
        assertEquals("Use /ss list", CommandLabel.with("glacierfreeze", "SS", () -> CommandLabel.localize("Use /glacierfreeze list")));
    }

    @Test
    void laterMessagesKeepTheLabelThatWasLastUsed() {
        CommandLabel.with("glacierreplay", "replay", () -> null);
        assertEquals("&7Open &f/replay controls", CommandLabel.localize("&7Open &f/glacierreplay controls"));
        CommandLabel.with("glacierreplay", "glacierreplay", () -> null);
        assertEquals("&7Open &f/glacierreplay controls", CommandLabel.localize("&7Open &f/glacierreplay controls"));
    }

    @Test
    void theWorkingAliasIsShownBeforeAnyoneUsesTheCommand() {
        CommandLabel.defaultLabel("glacierreplay", "replay");
        assertEquals("/replay stop", CommandLabel.localize("/glacierreplay stop"));
        CommandLabel.with("glacierreplay", "rplay", () -> null);
        CommandLabel.defaultLabel("glacierreplay", "replay");
        assertEquals("/rplay stop", CommandLabel.localize("/glacierreplay stop"));
    }

    @Test
    void commandMentionsAfterHexColorsStillUseThePlayersAlias() {
        CommandLabel.defaultLabel("glacierreplay", "replay");
        assertEquals("&#E2E8F0/replay stop", CommandLabel.localize("&#E2E8F0/glacierreplay stop"));
        assertEquals("&#e2e8f0/rplay stop", CommandLabel.with("glacierreplay", "rplay",
                () -> CommandLabel.localize("&#e2e8f0/glacierreplay stop")));
    }

    @Test
    void namespacedLabelsAndOtherCommandsAreLeftAlone() {
        assertEquals("/glacierfreeze x", CommandLabel.with("glacierfreeze", "glaciertabletop:glacierfreeze",
                () -> CommandLabel.localize("/glacierfreeze x")));
        assertEquals("/glacierfreezechat x and /glaciertabletop:glacierfreeze", CommandLabel.with("glacierfreeze", "freeze",
                () -> CommandLabel.localize("/glacierfreezechat x and /glaciertabletop:glacierfreeze")));
    }
}
