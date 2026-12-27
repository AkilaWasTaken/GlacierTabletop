package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import dev.glacierlabs.glaciertabletop.runtime.bridge.MainThreadGuard;
import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.config.YamlFile;
import dev.glacierlabs.glaciertabletop.runtime.platform.ScheduledTask;
import dev.glacierlabs.glaciertabletop.runtime.platform.TaskScheduler;
import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

public final class ModuleContext implements AutoCloseable {
    private final JavaPlugin plugin;
    private final String moduleId;
    private final YamlFile configuration;
    private final YamlFile messages;
    private final TextRenderer text;
    private final CommandMessages commandMessages;
    private final CommandRouter commands;
    private final ModuleManager modules;
    private final DataStore storage;
    private final Deque<Runnable> cleanups = new ArrayDeque<>();
    private final Map<ScheduledTask, Runnable> taskCleanups = new IdentityHashMap<>();
    private final TaskScheduler scheduler;
    private boolean closed;

    ModuleContext(JavaPlugin plugin,
                  String moduleId,
                  TextRenderer text,
                  CommandMessages commandMessages,
                  CommandRouter commands,
                  DataStore storage, ModuleManager modules) {
        this(plugin, moduleId, text, commandMessages, commands, storage, modules, TaskScheduler.create(plugin));
    }

    ModuleContext(JavaPlugin plugin, String moduleId, TextRenderer text,
                  CommandMessages commandMessages, CommandRouter commands, DataStore storage,
                  ModuleManager modules, TaskScheduler scheduler) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.moduleId = canonical(moduleId);
        this.text = Objects.requireNonNull(text, "text");
        this.commandMessages = Objects.requireNonNull(commandMessages, "commandMessages");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.modules = Objects.requireNonNull(modules, "modules");
        this.storage = Objects.requireNonNull(storage, "storage");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.configuration = new YamlFile(plugin, "modules/" + this.moduleId + ".yml");
        this.messages = new YamlFile(plugin, "lang/" + commandMessages.getLocale() + "/" + this.moduleId + ".yml");
    }

    public JavaPlugin getPlugin() {
        return plugin;
    }

    public String getModuleId() {
        return moduleId;
    }

    public YamlFile getConfiguration() {
        return configuration;
    }

    public YamlFile getMessages() {
        return messages;
    }

    public TextRenderer getText() {
        return text;
    }

    public CommandMessages getCommandMessages() {
        return commandMessages;
    }

    public <T> Optional<T> activeFeature(String id, Class<T> feature) {
        return modules.getActiveModule(id).filter(feature::isInstance).map(feature::cast);
    }

    public DataStore getStorage() {
        return storage;
    }

    public synchronized <T extends Listener> T listen(T listener) {
        requireRegistrationOpen();
        Objects.requireNonNull(listener, "listener");
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        cleanups.push(() -> HandlerList.unregisterAll(listener));
        return listener;
    }

    public synchronized <T extends BaseCommand> T command(T command) {
        requireRegistrationOpen();
        Objects.requireNonNull(command, "command");
        commands.mount(moduleId, command);
        cleanups.push(() -> commands.unmount(moduleId, command));
        return command;
    }

    public TaskScheduler getScheduler() {
        return scheduler;
    }

    public synchronized ScheduledTask repeat(Runnable work, long delayTicks, long periodTicks) {
        requireOpen();
        return track(scheduler.runGlobalTimer(guard(work), delayTicks, periodTicks));
    }

    public synchronized ScheduledTask later(Runnable work, long delayTicks) {
        requireOpen();
        Runnable guarded = guard(work);
        AtomicReference<ScheduledTask> scheduled = new AtomicReference<>();
        Runnable complete = () -> {
            ScheduledTask finished = scheduled.getAndSet(ScheduledTask.NONE);
            if (finished != null) {
                untrack(finished);
            }
        };
        Runnable once = () -> {
            try {
                guarded.run();
            } finally {
                complete.run();
            }
        };
        ScheduledTask task = scheduler.runGlobalLater(once, delayTicks);
        if (task != ScheduledTask.NONE && scheduled.compareAndSet(null, task)) {
            track(task);
        }
        return task;
    }

    public void async(Runnable work) {
        Objects.requireNonNull(work, "work");
        Runnable guarded = () -> {
            try {
                work.run();
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unhandled exception in an async task owned by module '" + moduleId + "'.", exception);
            }
        };
        if (storage instanceof Executor) {
            ((Executor) storage).execute(guarded);
        } else {
            scheduler.runAsync(guarded);
        }
    }

    public synchronized ScheduledTask track(ScheduledTask task) {
        Objects.requireNonNull(task, "task");
        if (closed) {
            task.cancel();
            return task;
        }
        if (taskCleanups.containsKey(task)) {
            return task;
        }
        Runnable cleanup = () -> {
            if (!task.isCancelled()) {
                task.cancel();
            }
        };
        taskCleanups.put(task, cleanup);
        cleanups.push(cleanup);
        return task;
    }

    public synchronized void untrack(ScheduledTask task) {
        if (task == null) {
            return;
        }
        Runnable cleanup = taskCleanups.remove(task);
        if (cleanup != null) {
            cleanups.remove(cleanup);
        }
    }

    private Runnable guard(Runnable work) {
        Objects.requireNonNull(work, "work");
        return () -> {
            try {
                work.run();
            } catch (RuntimeException exception) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unhandled exception in a task owned by module '" + moduleId + "'.", exception);
            }
        };
    }

    public synchronized void onClose(Runnable cleanup) {
        requireRegistrationOpen();
        cleanups.push(Objects.requireNonNull(cleanup, "cleanup"));
    }

    @Override
    public synchronized void close() {
        MainThreadGuard.requirePrimaryThread();
        if (closed) {
            return;
        }
        closed = true;

        while (!cleanups.isEmpty()) {
            try {
                cleanups.pop().run();
            } catch (RuntimeException | LinkageError exception) {
                plugin.getLogger().log(Level.WARNING,
                        "Could not release a resource owned by module '" + moduleId + "'.", exception);
            }
        }
        taskCleanups.clear();
    }

    private void requireRegistrationOpen() {
        MainThreadGuard.requirePrimaryThread();
        requireOpen();
    }

    private void requireOpen() {
        if (closed) {
            throw new IllegalStateException("The module context for '" + moduleId + "' is closed");
        }
    }

    private static String canonical(String input) {
        String value = Objects.requireNonNull(input, "moduleId").trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Module ID cannot be empty");
        }
        return value;
    }
}
