package dev.glacierlabs.glaciertabletop.runtime;

import dev.glacierlabs.glaciertabletop.api.GlacierTabletopApi;
import dev.glacierlabs.glaciertabletop.runtime.bridge.GlacierTabletopApiService;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.config.GlobalSettings;
import dev.glacierlabs.glaciertabletop.runtime.config.ModuleStateStore;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.BuiltInModules;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleManager;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.storage.StorageEngine;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import dev.glacierlabs.glaciertabletop.runtime.util.gui.InventoryViews;
import fr.mrmicky.fastinv.FastInv;
import fr.mrmicky.fastinv.FastInvManager;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.logging.Level;

public final class GlacierTabletopRuntime {
    private final JavaPlugin plugin;
    private StorageEngine storage;
    private CommandRouter commandRouter;
    private ModuleManager moduleManager;
    private GlacierTabletopApiService apiService;
    private boolean started;
    private boolean stopped;

    public GlacierTabletopRuntime(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public void start() {
        if (stopped) {
            throw new IllegalStateException("GlacierTabletop runtime has already been stopped");
        }
        if (started) {
            throw new IllegalStateException("GlacierTabletop runtime is already started");
        }
        started = true;

        Platform.init(plugin);
        if (Platform.isFolia()) {
            plugin.getLogger().info("Folia detected; using region schedulers.");
        }
        FastInvManager.register(plugin);

        GlobalSettings globalSettings = new GlobalSettings(plugin);
        TextRenderer textRenderer = new TextRenderer(plugin);

        this.storage = StorageEngine.start(plugin);
        if (storage.isAvailable()) {
            plugin.getLogger().info("Storage backend: " + storage.backend() + ".");
        }

        ModuleStateStore stateStore = new ModuleStateStore(plugin);
        CommandMessages commandMessages = new CommandMessages(globalSettings, textRenderer);
        this.commandRouter = new CommandRouter(plugin, commandMessages);

        this.moduleManager = new ModuleManager(
                plugin, stateStore, textRenderer, commandMessages, commandRouter, storage.store()
        );
        BuiltInModules.registerAll(moduleManager, commandRouter);
        moduleManager.enableConfiguredModules();

        GlacierTabletopApiService service = new GlacierTabletopApiService(plugin, moduleManager);
        this.apiService = service;
        plugin.getServer().getServicesManager().register(
                GlacierTabletopApi.class, service, plugin, ServicePriority.Normal
        );
    }

    public void stop() {
        if (stopped) {
            return;
        }
        stopped = true;

        GlacierTabletopApiService activeApi = apiService;
        apiService = null;
        if (activeApi != null) {
            activeApi.invalidate();
        }
        safely("unregister GlacierTabletop services", () -> plugin.getServer().getServicesManager().unregisterAll(plugin));

        if (moduleManager != null) {
            safely("disable GlacierTabletop modules", moduleManager::disableAll);
        }
        if (!Platform.isFolia() || plugin.isEnabled()) {
            safely("close GlacierTabletop menus", () -> Platform.forEachOnline(player -> {
                InventoryHolder holder = InventoryViews.holder(player);
                if (holder instanceof FastInv) {
                    player.closeInventory();
                }
            }));
        }
        if (commandRouter != null) {
            safely("clear GlacierTabletop command routes", commandRouter::clear);
        }
        safely("cancel scheduled tasks", () -> Platform.scheduler().cancelAll());
        if (storage != null) {
            safely("close the storage engine", storage::close);
        }
    }

    private void safely(String action, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException | LinkageError exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not " + action + ".", exception);
        }
    }
}
