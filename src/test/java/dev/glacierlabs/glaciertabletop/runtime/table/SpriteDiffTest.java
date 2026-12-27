package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpriteDiffTest {
    private static Sprite piece(String key, double x, int color) {
        return Sprite.quad(key, x, 1, 1, 1, 5, color);
    }

    @Test
    void newKeyIsAdded() {
        SpriteDiff diff = SpriteDiff.of(Map.of(), List.of(piece("a", 1, 1)));
        assertEquals(List.of("a"), diff.added().stream().map(Sprite::key).toList());
        assertTrue(diff.removed().isEmpty());
    }

    @Test
    void missingKeyIsRemoved() {
        SpriteDiff diff = SpriteDiff.of(Map.of("a", piece("a", 1, 1)), List.of());
        assertEquals(List.of("a"), diff.removed());
    }

    @Test
    void sameKeyNewPlaceMoves() {
        SpriteDiff diff = SpriteDiff.of(Map.of("a", piece("a", 1, 1)), List.of(piece("a", 2, 1)));
        assertEquals(1, diff.moved().size());
        assertTrue(diff.restyled().isEmpty());
        assertTrue(diff.added().isEmpty());
    }

    @Test
    void sameKeyNewColourRestyles() {
        SpriteDiff diff = SpriteDiff.of(Map.of("a", piece("a", 1, 1)), List.of(piece("a", 1, 2)));
        assertEquals(1, diff.restyled().size());
        assertTrue(diff.moved().isEmpty());
    }

    @Test
    void unchangedSpriteIsLeftAlone() {
        SpriteDiff diff = SpriteDiff.of(Map.of("a", piece("a", 1, 1)), List.of(piece("a", 1, 1)));
        assertTrue(diff.isEmpty());
    }

    @Test
    void kindChangeReplacesTheEntity() {
        Sprite quad = Sprite.quad("a", 1, 1, 0.2, 0.2, 2, Theme.WHITE);
        SpriteDiff diff = SpriteDiff.of(Map.of("a", Sprite.text("a", 1, 1, 5, "x", 1.0)), List.of(quad));
        assertEquals(List.of("a"), diff.removed());
        assertEquals(1, diff.added().size());
    }

    @Test
    void duplicateKeysKeepTheLast() {
        SpriteDiff diff = SpriteDiff.of(Map.of(), List.of(piece("a", 1, 1), piece("a", 3, 1)));
        assertEquals(1, diff.added().size());
        assertEquals(3, diff.added().get(0).x(), 1e-9);
    }
}
