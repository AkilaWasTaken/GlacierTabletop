package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.Sound;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NamesTest {
    @Test
    void soundsResolveByName() {
        assertEquals(Sound.ENTITY_VILLAGER_NO, Names.sound("entity_villager_no"));
        assertNull(Names.sound("NOT_A_SOUND"));
        assertEquals(Sound.UI_BUTTON_CLICK, Names.sound("bad", Sound.UI_BUTTON_CLICK));
        assertThrows(IllegalArgumentException.class, () -> Names.soundOrThrow("bad"));
    }

    @Test
    void notFoliaInTests() {
        assertFalse(Platform.isFolia());
    }
}
