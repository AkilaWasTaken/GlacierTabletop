package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.config.GlobalSettings;
import dev.glacierlabs.glaciertabletop.runtime.config.ModuleStateStore;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import dev.glacierlabs.glaciertabletop.testsupport.BukkitTestServer;
import dev.glacierlabs.glaciertabletop.testsupport.InMemoryDataStore;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleManagerTest {
    @TempDir
    File dataFolder;

    @Test
    void concurrentRegionRequestsDoNotEnableTheSameModuleTwice() throws Exception {
        JavaPlugin plugin = BukkitTestServer.plugin(dataFolder);
        ModuleManager modules = manager(plugin, new ModuleStateStore(plugin));
        CountDownLatch enabling = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger starts = new AtomicInteger();
        modules.register(new TestModule("test", () -> {
            starts.incrementAndGet();
            enabling.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
        }));
        FutureTask<Boolean> first = new FutureTask<>(() -> modules.enable("test"));
        FutureTask<Boolean> second = new FutureTask<>(() -> modules.enable("test"));
        Thread firstRegion = startRegion(first);
        Thread secondRegion = null;
        try {
            assertTrue(enabling.await(5, TimeUnit.SECONDS));
            secondRegion = startRegion(second);
            awaitBlockedRequest(secondRegion);
            release.countDown();
            assertTrue(first.get(5, TimeUnit.SECONDS));
            assertTrue(second.get(5, TimeUnit.SECONDS));
            assertEquals(1, starts.get());
        } finally {
            release.countDown();
            firstRegion.join(5_000);
            if (secondRegion != null) {
                secondRegion.join(5_000);
            }
            modules.disableAll();
        }
    }


    private static ModuleManager manager(JavaPlugin plugin, ModuleStateStore state) {
        TextRenderer text = new TextRenderer(plugin);
        CommandMessages messages = new CommandMessages(new GlobalSettings(plugin), text);
        return new ModuleManager(plugin, state, text, messages, new CommandRouter(plugin, messages),
                new InMemoryDataStore());
    }

    private static Thread startRegion(Runnable request) {
        Thread region = new Thread(() -> BukkitTestServer.runAsRegionTickThread(request));
        region.setDaemon(true);
        region.start();
        return region;
    }

    private static void awaitBlockedRequest(Thread region) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        Thread.State state = region.getState();
        while (state != Thread.State.BLOCKED && state != Thread.State.TIMED_WAITING
                && System.nanoTime() < deadline) {
            Thread.sleep(1);
            state = region.getState();
        }
        assertTrue(state == Thread.State.BLOCKED || state == Thread.State.TIMED_WAITING);
    }

    private interface Enable {
        void run() throws InterruptedException;
    }

    private static final class TestModule implements HubModule {
        private final String id;
        private final Enable enable;

        private TestModule(String id, Enable enable) {
            this.id = id;
            this.enable = enable;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getName() {
            return id;
        }

        @Override
        public String getDescription() {
            return "Test module";
        }

        @Override
        public String getVersion() {
            return "1";
        }

        @Override
        public void enable(ModuleContext context) throws InterruptedException {
            enable.run();
        }

        @Override
        public void disable() {
        }
    }
}
