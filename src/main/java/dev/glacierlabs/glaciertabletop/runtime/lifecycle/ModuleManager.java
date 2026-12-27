package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import dev.glacierlabs.glaciertabletop.api.event.GlacierTabletopModuleDisabledEvent;
import dev.glacierlabs.glaciertabletop.api.event.GlacierTabletopModuleEnabledEvent;
import dev.glacierlabs.glaciertabletop.api.model.ModuleInfo;
import dev.glacierlabs.glaciertabletop.runtime.bridge.MainThreadGuard;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.config.ModuleStateStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.StorageUnavailableException;
import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class ModuleManager {
    private final JavaPlugin plugin;
    private final ModuleStateStore stateStore;
    private final TextRenderer text;
    private final CommandMessages commandMessages;
    private final CommandRouter commands;
    private final DataStore storage;
    private final Map<String, HubModule> modules = new LinkedHashMap<>();
    private final Map<String, Activation> active = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, String> failures = new ConcurrentHashMap<>();

    public ModuleManager(JavaPlugin plugin,
                         ModuleStateStore stateStore,
                         TextRenderer text,
                         CommandMessages commandMessages,
                         CommandRouter commands,
                         DataStore storage) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore");
        this.text = Objects.requireNonNull(text, "text");
        this.commandMessages = Objects.requireNonNull(commandMessages, "commandMessages");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.storage = Objects.requireNonNull(storage, "storage");
    }

    public synchronized void register(HubModule module) {
        MainThreadGuard.requirePrimaryThread();
        Objects.requireNonNull(module, "module");
        String moduleId = canonical(module.getId());
        if (modules.containsKey(moduleId)) {
            throw new IllegalArgumentException("Duplicate module ID: " + moduleId);
        }
        modules.put(moduleId, module);
    }

    public synchronized void enableConfiguredModules() {
        MainThreadGuard.requirePrimaryThread();
        for (Map.Entry<String, HubModule> entry : modules.entrySet()) {
            HubModule module = entry.getValue();
            if (!module.isForced() && !stateStore.isEnabled(entry.getKey())) {
                continue;
            }

            boolean enabled = enable(entry.getKey(), false, false);
            if (!enabled && module.isForced()) {
                throw new IllegalStateException("Required module '" + entry.getKey() + "' failed to enable");
            }
        }
    }

    public synchronized boolean enable(String moduleId) {
        return enable(moduleId, true, true);
    }

    public synchronized boolean disable(String moduleId) {
        return disable(moduleId, false, true, true);
    }

    public synchronized boolean reload(String moduleId) {
        MainThreadGuard.requirePrimaryThread();
        String id = canonicalOrEmpty(moduleId);
        if (!active.containsKey(id)) {
            return false;
        }
        if (!disable(id, true, false, true)) {
            return false;
        }
        return enable(id, false, true);
    }

    public synchronized void disableAll() {
        MainThreadGuard.requirePrimaryThread();
        List<String> moduleIds;
        synchronized (active) {
            moduleIds = new ArrayList<>(active.keySet());
        }
        Collections.reverse(moduleIds);
        for (String moduleId : moduleIds) {
            disable(moduleId, true, false, false);
        }
        commands.clear();
    }

    public Optional<HubModule> getModule(String moduleId) {
        return Optional.ofNullable(modules.get(canonicalOrEmpty(moduleId)));
    }

    public Optional<HubModule> getActiveModule(String moduleId) {
        Activation activation = active.get(canonicalOrEmpty(moduleId));
        return activation == null ? Optional.empty() : Optional.of(activation.module);
    }

    public boolean isEnabled(String moduleId) {
        return active.containsKey(canonicalOrEmpty(moduleId));
    }

    public Optional<String> getFailure(String moduleId) {
        return Optional.ofNullable(failures.get(canonicalOrEmpty(moduleId)));
    }

    public Set<String> getRegisteredModuleIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(modules.keySet()));
    }

    public List<ModuleInfo> getModuleSnapshots() {
        List<ModuleInfo> snapshots = new ArrayList<>(modules.size());
        for (Map.Entry<String, HubModule> entry : modules.entrySet()) {
            snapshots.add(snapshot(entry.getKey(), entry.getValue()));
        }
        return Collections.unmodifiableList(snapshots);
    }

    public Optional<ModuleInfo> getModuleSnapshot(String moduleId) {
        String id = canonicalOrEmpty(moduleId);
        HubModule module = modules.get(id);
        return module == null ? Optional.empty() : Optional.of(snapshot(id, module));
    }

    private boolean enable(String input, boolean persist, boolean publishEvent) {
        MainThreadGuard.requirePrimaryThread();
        String moduleId = canonicalOrEmpty(input);
        if (active.containsKey(moduleId)) {
            return true;
        }

        HubModule module = modules.get(moduleId);
        if (module == null) {
            plugin.getLogger().warning("Unknown module '" + input + "'.");
            return false;
        }

        ModuleContext context = null;
        try {
            context = new ModuleContext(plugin, moduleId, text, commandMessages, commands, storage, this);
            module.enable(context);
        } catch (Exception | LinkageError exception) {
            if (context != null) {
                context.close();
            }
            try {
                module.disable();
            } catch (Exception | LinkageError cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            if (causedByUnavailableStorage(exception)) {
                plugin.getLogger().warning("Module '" + moduleId + "' needs storage, which is unavailable "
                        + "(see the storage error above). It will stay off.");
                failures.put(moduleId, "Storage is unavailable.");
            } else {
                plugin.getLogger().log(Level.SEVERE, "Could not enable module '" + moduleId + "'.", exception);
                failures.put(moduleId, describe(exception));
            }
            return false;
        }

        active.put(moduleId, new Activation(module, context));
        failures.remove(moduleId);
        if (persist && !module.isForced()) {
            persist(moduleId, true);
        }
        plugin.getLogger().info("Enabled module '" + moduleId + "' v" + module.getVersion() + ".");
        if (publishEvent) {
            publishEnabled(moduleId, module);
        }
        return true;
    }

    private static String describe(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        String type = root.getClass().getSimpleName();
        return message == null || message.trim().isEmpty() ? type : type + ": " + message.trim();
    }

    private static boolean causedByUnavailableStorage(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof StorageUnavailableException) {
                return true;
            }
        }
        return false;
    }

    private boolean disable(String input, boolean force, boolean persist, boolean publishEvent) {
        MainThreadGuard.requirePrimaryThread();
        String moduleId = canonicalOrEmpty(input);
        Activation activation = active.get(moduleId);
        if (activation == null) {
            if (persist && modules.containsKey(moduleId) && failures.remove(moduleId) != null) {
                persistDisabled(moduleId);
                return true;
            }
            return false;
        }
        if (activation.module.isForced() && !force) {
            plugin.getLogger().warning("Module '" + moduleId + "' is required and cannot be disabled.");
            return false;
        }

        active.remove(moduleId);
        activation.context.close();
        try {
            activation.module.disable();
        } catch (Exception | LinkageError exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not fully disable module '" + moduleId + "'.", exception);
        }

        if (persist && !activation.module.isForced()) {
            persistDisabled(moduleId);
        }
        plugin.getLogger().info("Disabled module '" + moduleId + "' v"
                + activation.module.getVersion() + ".");
        if (publishEvent) {
            publishDisabled(moduleId, activation.module);
        }
        return true;
    }

    private ModuleInfo snapshot(String moduleId, HubModule module) {
        return new ModuleInfo(
                moduleId,
                module.getName(),
                module.getDescription(),
                module.getVersion(),
                active.containsKey(moduleId),
                module.isForced(),
                !module.isForced()
        );
    }

    private void publishEnabled(String moduleId, HubModule module) {
        try {
            plugin.getServer().getPluginManager().callEvent(
                    new GlacierTabletopModuleEnabledEvent(snapshot(moduleId, module))
            );
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not publish the enabled event for module '" + moduleId + "'.", exception);
        }
    }

    private void publishDisabled(String moduleId, HubModule module) {
        try {
            plugin.getServer().getPluginManager().callEvent(
                    new GlacierTabletopModuleDisabledEvent(snapshot(moduleId, module))
            );
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not publish the disabled event for module '" + moduleId + "'.", exception);
        }
    }

    private void persistDisabled(String moduleId) {
        persist(moduleId, false);
    }

    private void persist(String moduleId, boolean enabled) {
        try {
            stateStore.setEnabled(moduleId, enabled);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Could not save the state of module '" + moduleId + "'.", exception);
        }
    }

    private static String canonical(String input) {
        String value = Objects.requireNonNull(input, "moduleId").trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Module ID cannot be empty");
        }
        return value;
    }

    private static String canonicalOrEmpty(String input) {
        return input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
    }

    private static final class Activation {
        private final HubModule module;
        private final ModuleContext context;

        private Activation(HubModule module, ModuleContext context) {
            this.module = module;
            this.context = context;
        }
    }
}
