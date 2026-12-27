package dev.glacierlabs.glaciertabletop.runtime.platform;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

final class FoliaTaskScheduler implements TaskScheduler {
    private final Plugin plugin;

    FoliaTaskScheduler(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public ScheduledTask runGlobal(Runnable work) {
        return wrap(Bukkit.getGlobalRegionScheduler().run(plugin, task -> work.run()));
    }

    @Override
    public ScheduledTask runGlobalLater(Runnable work, long delayTicks) {
        return delayTicks <= 0L ? runGlobal(work)
                : wrap(Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> work.run(), delayTicks));
    }

    @Override
    public ScheduledTask runGlobalTimer(Runnable work, long delayTicks, long periodTicks) {
        return wrap(Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, task -> work.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks)));
    }

    @Override
    public void runFor(Entity entity, Runnable work) {
        runFor(entity, work, null);
    }

    @Override
    public void runFor(Entity entity, Runnable work, Runnable retired) {
        if (Platform.ownsEntity(entity)) {
            work.run();
        } else if (entity.getScheduler().run(plugin, task -> work.run(), retired) == null && retired != null) {
            retired.run();
        }
    }

    @Override
    public void runAt(Location location, Runnable work) {
        Bukkit.getRegionScheduler().execute(plugin, location, work);
    }

    @Override
    public ScheduledTask runForLater(Entity entity, Runnable work, long delayTicks) {
        return wrap(entity.getScheduler().runDelayed(plugin, task -> work.run(), null, Math.max(1L, delayTicks)));
    }

    @Override
    public ScheduledTask runForTimer(Entity entity, Runnable work, long delayTicks, long periodTicks) {
        return wrap(entity.getScheduler().runAtFixedRate(plugin, task -> work.run(), null,
                Math.max(1L, delayTicks), Math.max(1L, periodTicks)));
    }

    @Override
    public void runAsync(Runnable work) {
        Bukkit.getAsyncScheduler().runNow(plugin, task -> work.run());
    }

    @Override
    public void cancelAll() {
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
    }

    private static ScheduledTask wrap(io.papermc.paper.threadedregions.scheduler.ScheduledTask task) {
        if (task == null) {
            return ScheduledTask.NONE;
        }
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
