package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.function.Consumer;

public final class Platform {
    private static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private static volatile TaskScheduler scheduler;

    private Platform() {
    }

    public static void init(Plugin plugin) {
        scheduler = TaskScheduler.create(plugin);
    }

    public static TaskScheduler scheduler() {
        TaskScheduler active = scheduler;
        if (active == null) {
            throw new IllegalStateException("Platform.init has not been called");
        }
        return active;
    }

    public static void runFor(Entity entity, Runnable work) {
        TaskScheduler active = scheduler;
        if (active == null) {
            work.run();
            return;
        }
        active.runFor(entity, work);
    }

    public static void runFor(Entity entity, Runnable work, Runnable retired) {
        TaskScheduler active = scheduler;
        if (active == null) {
            work.run();
            return;
        }
        active.runFor(entity, work, retired);
    }

    public static void runAt(Location location, Runnable work) {
        TaskScheduler active = scheduler;
        if (active == null || location == null || location.getWorld() == null) {
            return;
        }
        active.runAt(location, work);
    }

    public static void forEachOnline(Consumer<Player> action) {
        for (Player player : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            runFor(player, () -> action.accept(player));
        }
    }

    public static void runGlobal(Runnable work) {
        TaskScheduler active = scheduler;
        if (active == null || (!isFolia() && Bukkit.isPrimaryThread())) {
            work.run();
            return;
        }
        active.runGlobal(work);
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static boolean halted() {
        return FOLIA && Bukkit.isStopping();
    }

    public static boolean ownsEntity(Entity entity) {
        return FOLIA ? Bukkit.isOwnedByCurrentRegion(entity) : Bukkit.isPrimaryThread();
    }

    public static boolean teleport(Entity entity, Location target) {
        if (!FOLIA) {
            return entity.teleport(target);
        }
        entity.teleportAsync(target);
        return true;
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        }
    }
}
