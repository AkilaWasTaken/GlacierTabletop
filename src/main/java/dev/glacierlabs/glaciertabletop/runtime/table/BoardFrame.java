package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.List;

public record BoardFrame(double offsetX, double offsetY, double factor) {

    public static BoardFrame fit(double width, double height) {
        double split = Chrome.split(width, height);
        double factor = Math.min((Theme.WIDTH - split) / width, Theme.HEIGHT / height);
        return new BoardFrame(Chrome.paneCenter(split) - width * factor / 2, (Theme.HEIGHT - height * factor) / 2, factor);
    }

    public Sprite place(Sprite sprite) {
        return new Sprite(sprite.key(), sprite.kind(), offsetX + sprite.x() * factor, offsetY + sprite.y() * factor,
                sprite.width() * factor, sprite.height() * factor, sprite.layer(), sprite.text(), sprite.color(),
                sprite.scale() * factor, sprite.item(), sprite.roll(), sprite.effect(), sprite.delay());
    }

    public Hotspot place(Hotspot hotspot) {
        return new Hotspot(hotspot.id(), offsetX + hotspot.x() * factor, offsetY + hotspot.y() * factor,
                hotspot.width() * factor, hotspot.height() * factor);
    }

    public List<Sprite> placeSprites(List<Sprite> sprites) {
        List<Sprite> placed = new ArrayList<>(sprites.size());
        for (Sprite sprite : sprites) {
            placed.add(place(sprite));
        }
        return placed;
    }

    public List<Hotspot> placeHotspots(List<Hotspot> hotspots) {
        List<Hotspot> placed = new ArrayList<>(hotspots.size());
        for (Hotspot hotspot : hotspots) {
            placed.add(place(hotspot));
        }
        return placed;
    }
}
