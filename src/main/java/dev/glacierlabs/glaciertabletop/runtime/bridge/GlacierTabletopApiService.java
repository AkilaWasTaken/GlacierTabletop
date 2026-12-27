package dev.glacierlabs.glaciertabletop.runtime.bridge;

import dev.glacierlabs.glaciertabletop.api.GlacierTabletopApi;
import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.api.TabletopApi;
import dev.glacierlabs.glaciertabletop.api.model.ModuleInfo;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class GlacierTabletopApiService implements GlacierTabletopApi {
    private final JavaPlugin plugin;
    private final ModuleManager modules;
    private volatile boolean valid = true;

    public GlacierTabletopApiService(JavaPlugin plugin, ModuleManager modules) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.modules = Objects.requireNonNull(modules, "modules");
    }

    public void invalidate() {
        valid = false;
    }

    @Override
    public String getApiVersion() {
        requireAvailable();
        return API_VERSION;
    }

    @Override
    public String getPluginVersion() {
        requireAvailable();
        return plugin.getDescription().getVersion();
    }

    @Override
    public List<ModuleInfo> getModules() {
        requireAvailable();
        return modules.getModuleSnapshots();
    }

    @Override
    public Optional<ModuleInfo> getModule(String moduleId) {
        requireAvailable();
        return modules.getModuleSnapshot(canonicalId(moduleId));
    }

    @Override
    public boolean isModuleEnabled(String moduleId) {
        requireAvailable();
        return modules.isEnabled(canonicalId(moduleId));
    }

    @Override
    public Optional<TabletopApi> getTabletopApi() {
        return activeFeature(ModuleIds.TABLES, TabletopApi.class);
    }

    private <T> Optional<T> activeFeature(String moduleId, Class<T> apiType) {
        requireAvailable();
        return modules.getActiveModule(moduleId)
                .filter(apiType::isInstance)
                .map(apiType::cast);
    }

    private String canonicalId(String moduleId) {
        return Objects.requireNonNull(moduleId, "moduleId").trim().toLowerCase(Locale.ROOT);
    }

    private void requireAvailable() {
        MainThreadGuard.requirePrimaryThread();
        if (!valid || !plugin.isEnabled()) {
            throw new IllegalStateException("This GlacierTabletop API handle is no longer valid.");
        }
    }
}
