package dev.glacierlabs.glaciertabletop.runtime.modules.tables;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;
import dev.glacierlabs.glaciertabletop.runtime.table.GameDefinition;
import dev.glacierlabs.glaciertabletop.runtime.table.GameRegistry;
import dev.glacierlabs.glaciertabletop.runtime.table.LangText;
import dev.glacierlabs.glaciertabletop.runtime.table.TableEntities;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

final class WorldTables {
    private static final int SPIN_TICKS = 100;
    private static final double ICON_RISE = 1.15;
    private static final float ICON_SIZE = 0.9F;
    static final String COLLECTION = "world-tables";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private record Place(String world, int x, int y, int z) {
        static Place of(Block block) {
            return new Place(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }

        String id() {
            return world + ":" + x + ":" + y + ":" + z;
        }

        Location above() {
            World loaded = Bukkit.getWorld(world);
            return loaded == null ? null : new Location(loaded, x + 0.5, y + 1.45, z + 0.5);
        }
    }

    private record Spot(Place place, String game) {
    }

    private final DataStore store;
    private final LangText lang;
    private final String server;
    private final Map<Place, Spot> spots = new ConcurrentHashMap<>();
    private final Map<Place, TextDisplay> labels = new ConcurrentHashMap<>();
    private final Map<Place, ItemDisplay> icons = new ConcurrentHashMap<>();
    private int turn;
    private volatile boolean closed;

    WorldTables(DataStore store, LangText lang, String server) {
        this.store = store;
        this.lang = lang;
        this.server = server;
    }

    private String stored(Place place) {
        return server + "/" + place.id();
    }

    void load() {
        for (Map<String, Object> record : store.loadAll(COLLECTION)) {
            if (!ServerIdentity.owns(record.get(ServerIdentity.FIELD), server)) {
                continue;
            }
            try {
                Place place = new Place(String.valueOf(record.get("world")), ((Number) record.get("x")).intValue(),
                        ((Number) record.get("y")).intValue(), ((Number) record.get("z")).intValue());
                spots.putIfAbsent(place, new Spot(place, String.valueOf(record.get("game"))));
            } catch (RuntimeException broken) {
                Bukkit.getLogger().warning("[GlacierTabletop] Skipped a broken world table: " + record);
            }
        }
    }

    Optional<String> gameAt(Block block) {
        return spots.isEmpty() ? Optional.empty() : Optional.ofNullable(spots.get(Place.of(block))).map(Spot::game);
    }

    void set(Block block, String game) {
        remove(block);
        Place place = Place.of(block);
        spots.put(place, new Spot(place, game));
        Map<String, Object> record = new HashMap<>();
        record.put("id", place.id());
        record.put("world", place.world());
        record.put("x", place.x());
        record.put("y", place.y());
        record.put("z", place.z());
        record.put("game", game);
        record.put(ServerIdentity.FIELD, server);
        store.save(COLLECTION, stored(place), record);
        refresh();
    }

    boolean remove(Block block) {
        Place place = Place.of(block);
        if (spots.remove(place) == null) {
            return false;
        }
        TableEntities.remove(labels.remove(place));
        TableEntities.remove(icons.remove(place));
        store.delete(COLLECTION, stored(place));
        return true;
    }

    void refresh() {
        if (closed) {
            return;
        }
        Tabletop hub = Tabletop.get().orElse(null);
        turn++;
        for (Spot spot : spots.values()) {
            Location at = spot.place().above();
            if (at == null) {
                continue;
            }
            Platform.runAt(at, () -> {
                label(spot, at, hub);
                icon(spot, at.clone().add(0, ICON_RISE, 0));
            });
        }
    }

    private String hologram(GameDefinition game, Tabletop hub) {
        long open = hub == null ? 0 : hub.lobby().tables(game.id()).size();
        long playing = hub == null ? 0 : hub.playing(game.id());
        return String.join("\n", "§x§A§0§B§4§C§8§l✦ §x§E§2§E§8§F§0§l" + game.name(),
                lang.get("hologram.counts", "{open}", String.valueOf(open)),
                lang.get("hologram.playing", "{playing}", String.valueOf(playing)), lang.get("hologram.click"));
    }

    private void label(Spot spot, Location at, Tabletop hub) {
        if (!at.isChunkLoaded() || spots.get(spot.place()) != spot) {
            return;
        }
        Optional<GameDefinition> game = GameRegistry.get(spot.game());
        String text = game.map(definition -> hologram(definition, hub)).orElse(lang.get("hologram.disabled"));
        TextDisplay label = labels.get(spot.place());
        if (label == null || !label.isValid()) {
            label = at.getWorld().spawn(at, TextDisplay.class, display -> {
                TableEntities.tag(display);
                display.setBillboard(Display.Billboard.CENTER);
                display.setAlignment(TextDisplay.TextAlignment.CENTER);
                display.setBackgroundColor(Color.fromARGB(0x60151F2C));
                display.setShadowed(true);
            });
            labels.put(spot.place(), label);
        }
        label.text(LEGACY.deserialize(text));
    }

    private void icon(Spot spot, Location at) {
        GameDefinition game = GameRegistry.get(spot.game()).orElse(null);
        if (!at.isChunkLoaded() || spots.get(spot.place()) != spot) {
            return;
        }
        ItemDisplay icon = icons.get(spot.place());
        if (game == null) {
            TableEntities.remove(icons.remove(spot.place()));
            return;
        }
        if (icon == null || !icon.isValid()) {
            icon = at.getWorld().spawn(at, ItemDisplay.class, display -> {
                TableEntities.tag(display);
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
                display.setBrightness(new Display.Brightness(15, 15));
            });
            icons.put(spot.place(), icon);
        }
        if (icon.getItemStack().getType() != game.icon()) {
            icon.setItemStack(new ItemStack(game.icon()));
        }
        icon.setInterpolationDelay(0);
        icon.setInterpolationDuration(SPIN_TICKS);
        icon.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(turn * 120 % 360)),
                new Vector3f(ICON_SIZE), new Quaternionf()));
    }

    void clear() {
        closed = true;
        spots.clear();
        for (ItemDisplay icon : icons.values()) {
            TableEntities.remove(icon);
        }
        icons.clear();
        for (TextDisplay label : labels.values()) {
            TableEntities.remove(label);
        }
        labels.clear();
    }
}
