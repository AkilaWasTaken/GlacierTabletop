package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public final class Seat {
    private static final double RISE = 0.6;
    private static final double REACH = 4;
    private final Player player;
    private final ArmorStand mount;
    private final Location standUp;

    private Seat(Player player, ArmorStand mount, Location standUp) {
        this.player = player;
        this.mount = mount;
        this.standUp = standUp;
    }

    public static Seat sit(Player player) {
        Location standUp = player.getLocation();
        Location at = standUp.clone().add(0, RISE, 0);
        ArmorStand mount = player.getWorld().spawn(at, ArmorStand.class, stand -> {
            TableEntities.tag(stand);
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setSmall(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setCanTick(false);
            stand.setRotation(standUp.getYaw(), 0f);
        });
        mount.addPassenger(player);
        return new Seat(player, mount, standUp);
    }

    public boolean holds(Entity entity) {
        return mount.equals(entity);
    }

    public Player player() {
        return player;
    }

    public void stand() {
        if (Platform.halted()) {
            return;
        }
        if (mount.isValid()) {
            mount.eject();
        }
        TableEntities.remove(mount);
        if (player.isOnline() && !player.isDead() && near(player.getLocation())) {
            Platform.teleport(player, standUp);
        }
    }

    private boolean near(Location now) {
        return now.getWorld() == standUp.getWorld() && now.distanceSquared(standUp) < REACH * REACH;
    }
}
