package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.platform.ScheduledTask;
import io.papermc.paper.math.Position;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoidRoom {
    public static final int RADIUS = 8;
    private static final long RELEASE_DELAY_TICKS = 4L;
    private static final double REUSE_DISTANCE = 2.0;
    private static final Map<UUID, Room> ROOMS = new ConcurrentHashMap<>();

    private VoidRoom() {
    }

    private static final class Room {
        final World world;
        final int cx;
        final int cy;
        final int cz;
        final int floor;
        final List<Location> cells = new ArrayList<>();
        final List<UUID> hidden = new ArrayList<>();
        int holds;
        ScheduledTask pending = ScheduledTask.NONE;

        Room(World world, int cx, int cy, int cz, int floor) {
            this.world = world;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.floor = floor;
        }

        boolean near(Player player) {
            Location at = player.getLocation();
            return at.getWorld() == world
                    && Math.abs(at.getX() - (cx + 0.5)) <= REUSE_DISTANCE
                    && Math.abs(at.getZ() - (cz + 0.5)) <= REUSE_DISTANCE
                    && Math.abs(at.getY() - floor) <= REUSE_DISTANCE;
        }
    }

    public static void acquire(Plugin plugin, Player viewer) {
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        Room room = ROOMS.get(viewer.getUniqueId());
        if (room != null && room.near(viewer)) {
            room.holds++;
            room.pending.cancel();
            room.pending = ScheduledTask.NONE;
            return;
        }
        if (room != null) {
            room.pending.cancel();
            restore(plugin, viewer, room);
        }
        Room next = build(plugin, viewer);
        if (next != null) {
            next.holds = 1;
            ROOMS.put(viewer.getUniqueId(), next);
        }
    }

    public static void release(Plugin plugin, Player viewer) {
        if (viewer == null) {
            return;
        }
        Room room = ROOMS.get(viewer.getUniqueId());
        if (room == null) {
            return;
        }
        room.holds = Math.max(0, room.holds - 1);
        if (room.holds > 0) {
            return;
        }
        if (!viewer.isOnline()) {
            ROOMS.remove(viewer.getUniqueId(), room);
            return;
        }
        if (!plugin.isEnabled()) {
            ROOMS.remove(viewer.getUniqueId(), room);
            restore(plugin, viewer, room);
            return;
        }
        room.pending.cancel();
        room.pending = Platform.scheduler().runForLater(viewer, () -> {
            if (room.holds == 0 && ROOMS.remove(viewer.getUniqueId(), room)) {
                restore(plugin, viewer, room);
            }
        }, RELEASE_DELAY_TICKS);
    }

    private static Room build(Plugin plugin, Player viewer) {
        Location eye = viewer.getEyeLocation();
        Location feet = viewer.getLocation();
        World world = eye.getWorld();
        int cx = eye.getBlockX();
        int cy = eye.getBlockY();
        int cz = eye.getBlockZ();
        int floor = feet.getBlockY();
        Room room = new Room(world, cx, cy, cz, floor);
        BlockData wall = Material.BLACK_CONCRETE.createBlockData();
        BlockData air = Material.AIR.createBlockData();
        int minY = Math.max(world.getMinHeight(), cy - RADIUS);
        int maxY = Math.min(world.getMaxHeight() - 1, cy + RADIUS);
        Map<Position, BlockData> fake = new HashMap<>();
        for (int x = cx - RADIUS; x <= cx + RADIUS; x++) {
            for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    boolean shell = Math.abs(x - cx) == RADIUS || Math.abs(z - cz) == RADIUS
                            || y == cy - RADIUS || y == cy + RADIUS;
                    boolean ground = y < floor;
                    Block block = world.getBlockAt(x, y, z);
                    BlockData want = shell || ground ? wall : air;
                    if (want == air && block.getType().isAir()) {
                        continue;
                    }
                    fake.put(Position.block(x, y, z), want);
                    room.cells.add(block.getLocation());
                }
            }
        }
        viewer.sendMultiBlockChange(fake);
        double reach = RADIUS + 1.0;
        for (Entity entity : viewer.getNearbyEntities(reach, reach, reach)) {
            if (entity instanceof Player || TableEntities.tagged(entity) || entity.equals(viewer.getVehicle())) {
                continue;
            }
            viewer.hideEntity(plugin, entity);
            room.hidden.add(entity.getUniqueId());
        }
        return room;
    }

    private static boolean send(Player viewer, Location at, TileState tile) {
        try {
            viewer.sendBlockUpdate(at, tile);
            return true;
        } catch (IllegalArgumentException changed) {
            return false;
        }
    }

    private static void restore(Plugin plugin, Player viewer, Room room) {
        if (!viewer.isOnline()) {
            return;
        }
        Runnable work = () -> {
            if (viewer.getWorld() == room.world) {
                Map<Position, BlockData> real = new HashMap<>(room.cells.size() * 2);
                List<Block> tiles = new ArrayList<>();
                for (Location cell : room.cells) {
                    if (room.world.isChunkLoaded(cell.getBlockX() >> 4, cell.getBlockZ() >> 4)) {
                        Block block = cell.getBlock();
                        real.put(Position.block(cell), block.getBlockData());
                        if (block.getState(false) instanceof TileState) {
                            tiles.add(block);
                        }
                    }
                }
                viewer.sendMultiBlockChange(real);
                for (Block block : tiles) {
                    if (block.getState() instanceof TileState tile) {
                        send(viewer, block.getLocation(), tile);
                    }
                }
            }
            for (UUID id : room.hidden) {
                Entity entity = Bukkit.getEntity(id);
                if (entity != null) {
                    viewer.showEntity(plugin, entity);
                }
            }
        };
        if (Platform.ownsEntity(viewer)) {
            work.run();
        } else {
            Platform.runFor(viewer, work);
        }
    }
}
