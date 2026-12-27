package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.config.GlobalSettings;
import dev.glacierlabs.glaciertabletop.runtime.config.ModuleStateStore;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.platform.TaskScheduler;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import dev.glacierlabs.glaciertabletop.testsupport.BukkitTestServer;
import dev.glacierlabs.glaciertabletop.testsupport.InMemoryDataStore;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleContextSchedulingTest {
    @TempDir
    Path dataFolder;

    @AfterEach
    void clearScheduler() {
        BukkitTestServer.setScheduler(null);
    }

    @Test
    void workerCanScheduleDelayedModuleWorkAndCloseCancelsIt() throws Exception {
        AtomicReference<Runnable> queued = new AtomicReference<>();
        AtomicBoolean cancelled = new AtomicBoolean();
        stubScheduler("runTaskLater", queued::set, cancelled);

        AtomicBoolean ran = new AtomicBoolean();
        try (ModuleContext context = context()) {
            runOnWorker(() -> context.later(() -> ran.set(true), 10));
            assertFalse(ran.get());
        }
        assertTrue(cancelled.get());
    }

    @Test
    void delayedCallbackCompletingDuringSubmissionIsUntracked() throws Exception {
        AtomicReference<Thread> running = new AtomicReference<>();
        AtomicBoolean cancelled = new AtomicBoolean();
        stubScheduler("runTaskLater", callback -> {
            Thread region = new Thread(callback);
            region.setDaemon(true);
            running.set(region);
            region.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (region.isAlive() && region.getState() != Thread.State.BLOCKED
                    && System.nanoTime() < deadline) {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
            }
            assertTrue(!region.isAlive() || region.getState() == Thread.State.BLOCKED);
        }, cancelled);

        AtomicBoolean ran = new AtomicBoolean();
        try (ModuleContext context = context()) {
            context.later(() -> ran.set(true), 0);
            running.get().join(5_000);
            assertFalse(running.get().isAlive());
            assertTrue(ran.get());
        }
        assertFalse(cancelled.get());
    }

    @Test
    void bukkitGlobalWorkSubmittedByWorkerRunsOnTheServerThread() throws Exception {
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder.toFile());
        Platform.init(plugin);
        AtomicReference<Runnable> queued = new AtomicReference<>();
        stubScheduler("runTask", queued::set, new AtomicBoolean());

        AtomicReference<Thread> ranOn = new AtomicReference<>();
        runOnWorker(() -> Platform.runGlobal(() -> ranOn.set(Thread.currentThread())));
        assertNull(ranOn.get());
        queued.get().run();
        assertSame(Thread.currentThread(), ranOn.get());
    }

    private ModuleContext context() {
        return context(TaskScheduler::create);
    }

    private ModuleContext context(Function<JavaPlugin, TaskScheduler> scheduler) {
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder.toFile());
        TextRenderer text = new TextRenderer(plugin);
        CommandMessages messages = new CommandMessages(new GlobalSettings(plugin), text);
        CommandRouter commands = new CommandRouter(plugin, messages);
        InMemoryDataStore storage = new InMemoryDataStore();
        ModuleManager modules = new ModuleManager(plugin, new ModuleStateStore(plugin), text, messages, commands, storage);
        return new ModuleContext(plugin, "test", text, messages, commands, storage, modules, scheduler.apply(plugin));
    }

    private static void runOnWorker(Runnable action) throws Exception {
        FutureTask<Void> task = new FutureTask<>(action, null);
        Thread worker = new Thread(task);
        worker.setDaemon(true);
        worker.start();
        task.get(5, TimeUnit.SECONDS);
    }

    private static void stubScheduler(String submissionMethod, Consumer<Runnable> enqueue,
                                      AtomicBoolean cancelled) {
        BukkitTask task = (BukkitTask) Proxy.newProxyInstance(BukkitTask.class.getClassLoader(),
                new Class<?>[] {BukkitTask.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "isCancelled":
                            return cancelled.get();
                        case "cancel":
                            cancelled.set(true);
                            return null;
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
        BukkitScheduler scheduler = (BukkitScheduler) Proxy.newProxyInstance(BukkitScheduler.class.getClassLoader(),
                new Class<?>[] {BukkitScheduler.class}, (proxy, method, args) -> {
                    if (!submissionMethod.equals(method.getName())) {
                        throw new UnsupportedOperationException(method.getName());
                    }
                    enqueue.accept((Runnable) args[1]);
                    return task;
                });
        BukkitTestServer.setScheduler(scheduler);
    }
}
