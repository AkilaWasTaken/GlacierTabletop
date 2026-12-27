package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

final class BukkitTaskScheduler implements TaskScheduler {
    private final Plugin plugin;

    BukkitTaskScheduler(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public ScheduledTask runGlobal(Runnable work) {
        return wrap(Bukkit.getScheduler().runTask(plugin, work));
    }

    @Override
    public ScheduledTask runGlobalLater(Runnable work, long delayTicks) {
        return wrap(Bukkit.getScheduler().runTaskLater(plugin, work, Math.max(0L, delayTicks)));
    }

    @Override
    public ScheduledTask runGlobalTimer(Runnable work, long delayTicks, long periodTicks) {
        return wrap(Bukkit.getScheduler().runTaskTimer(plugin, work, Math.max(0L, delayTicks), Math.max(1L, periodTicks)));
    }

    @Override
    public void runFor(Entity entity, Runnable work) {
        if (Bukkit.isPrimaryThread()) {
            work.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, work);
        }
    }

    @Override
    public void runAt(Location location, Runnable work) {
        runFor(null, work);
    }

    @Override
    public ScheduledTask runForLater(Entity entity, Runnable work, long delayTicks) {
        return runGlobalLater(work, delayTicks);
    }

    @Override
    public ScheduledTask runForTimer(Entity entity, Runnable work, long delayTicks, long periodTicks) {
        return runGlobalTimer(work, delayTicks, periodTicks);
    }

    @Override
    public void runAsync(Runnable work) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, work);
    }

    @Override
    public void cancelAll() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }

    private static ScheduledTask wrap(BukkitTask task) {
        return new ScheduledTask() {
            @Override
            public void cancel() {
                task.cancel();
            }

            @Override
            public boolean isCancelled() {
                return task.isCancelled();
            }
        };
    }
}
