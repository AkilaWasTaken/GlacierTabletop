package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record SpriteDiff(List<Sprite> added, List<String> removed, List<Sprite> moved, List<Sprite> restyled,
                         List<Sprite> played, Map<String, Sprite> next) {

    public static SpriteDiff of(Map<String, Sprite> current, List<Sprite> wanted) {
        Map<String, Sprite> next = new LinkedHashMap<>();
        for (Sprite sprite : wanted) {
            next.remove(sprite.key());
            next.put(sprite.key(), sprite);
        }
        List<Sprite> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        List<Sprite> moved = new ArrayList<>();
        List<Sprite> restyled = new ArrayList<>();
        List<Sprite> played = new ArrayList<>();
        for (Map.Entry<String, Sprite> before : current.entrySet()) {
            Sprite after = next.get(before.getKey());
            if (after == null || after.kind() != before.getValue().kind()) {
                removed.add(before.getKey());
            }
        }
        for (Sprite sprite : next.values()) {
            Sprite before = current.get(sprite.key());
            if (before == null || before.kind() != sprite.kind()) {
                added.add(sprite);
                continue;
            }
            boolean moves = !before.samePlace(sprite);
            boolean restyles = !before.sameStyle(sprite);
            if (moves) {
                moved.add(sprite);
            }
            if (restyles) {
                restyled.add(sprite);
            }
            if (sprite.plays() && (moves || restyles || before.effect() != sprite.effect()
                    || before.delay() != sprite.delay())) {
                played.add(sprite);
            }
        }
        return new SpriteDiff(added, removed, moved, restyled, played, next);
    }

    public boolean isEmpty() {
        return added.isEmpty() && removed.isEmpty() && moved.isEmpty() && restyled.isEmpty() && played.isEmpty();
    }
}
