package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.util.LegacyColors;
import io.papermc.paper.entity.LookAnchor;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;

public final class Screen {
    private static final int POP_TICKS = 5;
    private static final int GONE_TICKS = 4;
    private static final int MOVE_TICKS = 6;
    private static final int GLIDE_TICKS = 20;
    private static final int SNAP_TICKS = 2;
    private static final int PULSE_TICKS = 4;
    private static final int SPIN_STEP_TICKS = 2;
    private static final int SPIN_STEPS = 6;
    private static final int FLIP_TICKS = 3;
    private static final double DROP_FROM = 0.6;
    private static final double WALK_AWAY = 2.25;
    private static final float CLICK_BOX_WIDTH = 5.5f;
    private static final float CLICK_BOX_HEIGHT = 4f;
    private static final Key THIN = Key.key("minecraft", "uniform");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private final Plugin plugin;
    private final Player viewer;
    private final ScreenGeometry.Plane plane;
    private final Location origin;
    private final float textRise;
    private final Map<String, Display> entities = new HashMap<>();
    private final Interaction clickBox;
    private Map<String, Sprite> sprites = new HashMap<>();
    private List<Hotspot> hotspots = List.of();
    private final ClientDisplays client = ClientDisplays.get();
    private final Set<Display> shown = new LinkedHashSet<>();
    private final Set<Display> added = new LinkedHashSet<>();
    private final Set<Display> changed = new LinkedHashSet<>();
    private final List<Integer> gone = new ArrayList<>();
    private Map<Long, List<Runnable>> queued = new TreeMap<>();
    private boolean removed;

    public Screen(Plugin plugin, Player viewer, ScreenGeometry.Plane plane) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.plane = plane;
        this.textRise = ClientVersion.textRise(viewer);
        World world = viewer.getWorld();
        this.origin = new Location(world, plane.center().getX(), plane.center().getY(), plane.center().getZ(),
                plane.yaw() + 180f, 0f);
        this.clickBox = world.spawn(viewer.getLocation().subtract(0, 1, 0), Interaction.class, box -> {
            TableEntities.tag(box);
            box.setVisibleByDefault(false);
            box.setInteractionWidth(CLICK_BOX_WIDTH);
            box.setInteractionHeight(CLICK_BOX_HEIGHT);
            box.setResponsive(false);
        });
        viewer.showEntity(plugin, clickBox);
        VoidRoom.acquire(plugin, viewer);
    }

    public static ScreenGeometry.Plane planeFor(Player viewer) {
        Location eye = viewer.getEyeLocation();
        return ScreenGeometry.plane(eye.toVector(), eye.getYaw(), Theme.DISTANCE, Theme.DROP, Theme.WIDTH, Theme.HEIGHT);
    }

    static void face(Player viewer) {
        Location eye = viewer.getEyeLocation();
        eye.setPitch(0);
        eye.add(eye.getDirection());
        viewer.lookAt(eye.getX(), eye.getY(), eye.getZ(), LookAnchor.EYES);
    }

    static boolean left(Player viewer, Location origin) {
        Location now = viewer.getLocation();
        return now.getWorld() != origin.getWorld() || now.distanceSquared(origin) > WALK_AWAY * WALK_AWAY;
    }

    public boolean owns(Entity entity) {
        return clickBox.equals(entity);
    }

    public void hotspots(List<Hotspot> next) {
        hotspots = List.copyOf(next);
    }

    public OptionalInt look() {
        Location eye = viewer.getEyeLocation();
        return ScreenGeometry.hotspotAt(plane, eye.toVector(), eye.getDirection(), hotspots);
    }

    public void render(List<Sprite> wanted) {
        if (removed) {
            return;
        }
        SpriteDiff diff = SpriteDiff.of(sprites, wanted);
        for (String key : diff.removed()) {
            Display old = entities.remove(key);
            Sprite last = sprites.get(key);
            if (old != null && last != null) {
                animate(old, last, 0f, 0f, GONE_TICKS, 0);
                later(old, () -> drop(old), GONE_TICKS + 1L);
            }
        }
        for (Sprite sprite : diff.added()) {
            spawn(sprite);
        }
        for (Sprite sprite : diff.moved()) {
            Display display = entities.get(sprite.key());
            if (display != null) {
                animate(display, sprite, 1f, 1f, moveTicks(sprite), sprite.delay());
            }
        }
        for (Sprite sprite : diff.restyled()) {
            Display display = entities.get(sprite.key());
            if (display == null) {
                continue;
            }
            if (sprite.effect() == Sprite.Effect.FLIP) {
                flip(display, sprite);
            } else {
                style(display, sprite);
            }
        }
        for (Sprite sprite : diff.played()) {
            Display display = entities.get(sprite.key());
            if (display != null) {
                play(display, sprite);
            }
        }
        sprites = diff.next();
        flush();
    }

    private void flush() {
        if (client != null) {
            changed.removeAll(added);
            client.send(viewer, origin, added, changed, gone);
        }
        added.clear();
        changed.clear();
        gone.clear();
        Map<Long, List<Runnable>> next = queued;
        queued = new TreeMap<>();
        next.forEach((ticks, works) -> Platform.scheduler().runForLater(viewer, () -> {
            if (!removed) {
                works.forEach(Runnable::run);
                flush();
            }
        }, ticks));
    }

    private void drop(Display display) {
        shown.remove(display);
        if (client != null) {
            gone.add(display.getEntityId());
        } else {
            display.remove();
        }
    }

    private Display create(Class<? extends Display> type, Sprite sprite) {
        Display display;
        if (client != null) {
            display = origin.getWorld().createEntity(origin, type);
            configure(display, sprite);
        } else {
            display = origin.getWorld().spawn(origin, type, fresh -> {
                TableEntities.tag(fresh);
                fresh.setVisibleByDefault(false);
                configure(fresh, sprite);
            });
            viewer.showEntity(plugin, display);
        }
        shown.add(display);
        added.add(display);
        return display;
    }

    private static int moveTicks(Sprite sprite) {
        return switch (sprite.effect()) {
            case GLIDE -> GLIDE_TICKS;
            case SNAP -> SNAP_TICKS;
            default -> MOVE_TICKS;
        };
    }

    private void spawn(Sprite sprite) {
        Display display = create(sprite.kind() == Sprite.Kind.ITEM ? ItemDisplay.class : TextDisplay.class, sprite);
        entities.put(sprite.key(), display);
        if (sprite.effect() == Sprite.Effect.DROP) {
            display.setTransformation(place(sprite.at(sprite.x(), DROP_FROM), 1f, 1f));
            int ticks = (int) Math.max(3, Math.round((sprite.y() - DROP_FROM) / 0.12));
            later(display, () -> move(display, place(sprite, 1f, 1f), ticks), 2 + sprite.delay());
            return;
        }
        later(display, () -> move(display, place(sprite, 1f, 1f), POP_TICKS), 2 + sprite.delay());
        if (sprite.plays()) {
            later(display, () -> play(display, sprite), 2 + POP_TICKS + sprite.delay());
        }
    }

    private void configure(Display display, Sprite sprite) {
        display.setBillboard(Display.Billboard.FIXED);
        display.setBrightness(new Display.Brightness(15, 15));
        display.setShadowRadius(0f);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(0);
        display.setTransformation(place(sprite, 0f, 0f));
        if (display instanceof ItemDisplay item) {
            item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        } else if (display instanceof TextDisplay text) {
            text.setLineWidth(4000);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setShadowed(false);
        }
        style(display, sprite);
    }

    private void style(Display display, Sprite sprite) {
        changed.add(display);
        if (display instanceof TextDisplay text) {
            if (sprite.kind() == Sprite.Kind.QUAD) {
                text.text(LEGACY.deserialize(" "));
                text.setInterpolationDelay(0);
                text.setInterpolationDuration(moveTicks(sprite));
                text.setBackgroundColor(Color.fromARGB(sprite.color()));
            } else {
                String colour = sprite.color() == 0 ? "" : Theme.section(sprite.color());
                Component line = LEGACY.deserialize(colour + LegacyColors.color(sprite.text()));
                text.text(sprite.kind() == Sprite.Kind.TEXT ? line.font(THIN) : line);
                text.setBackgroundColor(Color.fromARGB(0));
            }
        } else if (display instanceof ItemDisplay item) {
            item.setItemStack(sprite.item());
        }
    }

    private void play(Display display, Sprite sprite) {
        switch (sprite.effect()) {
            case PULSE -> {
                for (int beat = 0; beat < 3; beat++) {
                    int at = sprite.delay() + beat * PULSE_TICKS * 2;
                    later(display, () -> animate(display, sprite, 1.12f, 1.12f, PULSE_TICKS, 0), at);
                    later(display, () -> animate(display, sprite, 1f, 1f, PULSE_TICKS, 0), at + PULSE_TICKS);
                }
            }
            case SPIN -> {
                for (int step = 1; step <= SPIN_STEPS; step++) {
                    float roll = sprite.roll() + 120f * step;
                    later(display, () -> move(display, place(sprite, 1f, 1f, roll), SPIN_STEP_TICKS),
                            sprite.delay() + (long) (step - 1) * SPIN_STEP_TICKS);
                }
            }
            default -> {
            }
        }
    }

    private void flip(Display display, Sprite sprite) {
        later(display, () -> animate(display, sprite, 0f, 1f, FLIP_TICKS, 0), sprite.delay());
        later(display, () -> {
            style(display, sprite);
            animate(display, sprite, 1f, 1f, FLIP_TICKS, 0);
        }, sprite.delay() + FLIP_TICKS);
    }

    private void animate(Display display, Sprite sprite, float growX, float growY, int ticks, int delay) {
        if (delay > 0) {
            later(display, () -> animate(display, sprite, growX, growY, ticks, 0), delay);
            return;
        }
        move(display, place(sprite, growX, growY), ticks);
    }

    private Transformation place(Sprite sprite, float growX, float growY) {
        return place(sprite, growX, growY, sprite.roll());
    }

    private Transformation place(Sprite sprite, float growX, float growY, float roll) {
        return SpriteTransforms.of(sprite, plane, growX, growY, roll, textRise);
    }

    private void move(Display display, Transformation transformation, int ticks) {
        changed.add(display);
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(transformation);
    }

    private void later(Display display, Runnable work, long ticks) {
        if (ticks <= 0) {
            work.run();
            return;
        }
        queued.computeIfAbsent(ticks, wait -> new ArrayList<>()).add(() -> {
            if (shown.contains(display)) {
                work.run();
            }
        });
    }

    public void remove() {
        if (removed) {
            return;
        }
        removed = true;
        if (Platform.halted()) {
            return;
        }
        if (client == null) {
            shown.forEach(TableEntities::remove);
        } else if (viewer.isOnline()) {
            client.send(viewer, origin, List.of(), List.of(), shown.stream().map(Display::getEntityId).toList());
        }
        shown.clear();
        entities.clear();
        sprites.clear();
        TableEntities.remove(clickBox);
        VoidRoom.release(plugin, viewer);
    }
}
