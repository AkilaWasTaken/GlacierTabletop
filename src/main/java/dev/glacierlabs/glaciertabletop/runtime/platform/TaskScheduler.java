package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

public interface TaskScheduler {
    static TaskScheduler create(Plugin plugin) {
        return Platform.isFolia() ? new FoliaTaskScheduler(plugin) : new BukkitTaskScheduler(plugin);
    }

    ScheduledTask runGlobal(Runnable work);

    ScheduledTask runGlobalLater(Runnable work, long delayTicks);

    ScheduledTask runGlobalTimer(Runnable work, long delayTicks, long periodTicks);

    void runFor(Entity entity, Runnable work);

    default void runFor(Entity entity, Runnable work, Runnable retired) {
        runFor(entity, work);
    }

    void runAt(Location location, Runnable work);

    ScheduledTask runForLater(Entity entity, Runnable work, long delayTicks);

    ScheduledTask runForTimer(Entity entity, Runnable work, long delayTicks, long periodTicks);

    void runAsync(Runnable work);

    void cancelAll();
}
