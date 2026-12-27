package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleManager;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class ModuleAdminService {
    enum Result {
        CHANGED,
        ALREADY,
        REQUIRED,
        UNKNOWN,
        FAILED
    }

    enum State {
        RUNNING,
        STOPPED,
        FAILED
    }

    static final class Entry {
        final String id;
        final String name;
        final String description;
        final String version;
        final Material icon;
        final boolean required;
        final State state;
        final String failure;

        private Entry(String id, HubModule module, boolean running, String failure) {
            this.id = id;
            this.name = module.getName();
            this.description = module.getDescription();
            this.version = module.getVersion();
            this.icon = module.icon();
            this.required = module.isForced();
            this.state = running ? State.RUNNING : failure != null ? State.FAILED : State.STOPPED;
            this.failure = failure;
        }

        boolean running() {
            return state == State.RUNNING;
        }
    }

    static final class ReloadSummary {
        final int attempted;
        final List<String> failed;

        private ReloadSummary(int attempted, List<String> failed) {
            this.attempted = attempted;
            this.failed = Collections.unmodifiableList(new ArrayList<>(failed));
        }
    }

    private final ModuleManager modules;
    private final CommandRouter commands;
    private final CommandMessages globalMessages;

    ModuleAdminService(ModuleManager modules, CommandRouter commands, CommandMessages globalMessages) {
        this.modules = Objects.requireNonNull(modules, "modules");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.globalMessages = Objects.requireNonNull(globalMessages, "globalMessages");
    }

    List<String> ids() {
        return new ArrayList<>(modules.getRegisteredModuleIds());
    }

    Optional<Entry> entry(String moduleId) {
        String id = resolveId(moduleId);
        if (id == null) {
            return Optional.empty();
        }
        return modules.getModule(id).map(module -> new Entry(id, module, modules.isEnabled(id),
                modules.getFailure(id).orElse(null)));
    }

    List<Entry> entries() {
        List<Entry> entries = new ArrayList<>();
        for (String id : modules.getRegisteredModuleIds()) {
            entry(id).ifPresent(entries::add);
        }
        return entries;
    }

    List<String> switchable(boolean toOn) {
        List<String> ids = new ArrayList<>();
        for (Entry entry : entries()) {
            if (!entry.required && entry.running() != toOn) {
                ids.add(entry.id);
            }
        }
        return ids;
    }

    List<String> commandsOf(String moduleId) {
        List<String> labels = new ArrayList<>();
        for (Map.Entry<String, CommandRouter.RegisteredCommand> command : commands.snapshot().entrySet()) {
            if (command.getValue().getModuleId().equalsIgnoreCase(moduleId)) {
                labels.add(command.getKey());
            }
        }
        labels.sort(String.CASE_INSENSITIVE_ORDER);
        return labels;
    }

    Result enable(String moduleId) {
        String id = resolveId(moduleId);
        if (id == null) {
            return Result.UNKNOWN;
        }
        if (modules.isEnabled(id)) {
            return Result.ALREADY;
        }
        return modules.enable(id) ? Result.CHANGED : Result.FAILED;
    }

    Result disable(String moduleId) {
        String id = resolveId(moduleId);
        if (id == null) {
            return Result.UNKNOWN;
        }
        Optional<Entry> entry = entry(id);
        if (entry.isPresent() && entry.get().required) {
            return Result.REQUIRED;
        }
        if (!modules.isEnabled(id) && !modules.getFailure(id).isPresent()) {
            return Result.ALREADY;
        }
        return modules.disable(id) ? Result.CHANGED : Result.FAILED;
    }

    Result toggle(String moduleId) {
        String id = resolveId(moduleId);
        if (id == null) {
            return Result.UNKNOWN;
        }
        return modules.isEnabled(id) ? disable(id) : enable(id);
    }

    int enableAll() {
        int changed = 0;
        for (String id : modules.getRegisteredModuleIds()) {
            if (!modules.isEnabled(id) && modules.enable(id)) {
                changed++;
            }
        }
        return changed;
    }

    int disableAll() {
        List<String> ids = ids();
        Collections.reverse(ids);
        int changed = 0;
        for (String id : ids) {
            Optional<Entry> entry = entry(id);
            if (entry.isPresent() && !entry.get().required && entry.get().running() && modules.disable(id)) {
                changed++;
            }
        }
        return changed;
    }

    Result reload(String moduleId) {
        String id = resolveId(moduleId);
        if (id == null) {
            return Result.UNKNOWN;
        }
        if (ModuleIds.CORE.equals(id)) {
            return Result.REQUIRED;
        }
        if (!modules.isEnabled(id)) {
            return Result.ALREADY;
        }
        return modules.reload(id) ? Result.CHANGED : Result.FAILED;
    }

    ReloadSummary reloadAll() {
        globalMessages.reload();
        List<String> running = new ArrayList<>();
        for (String id : modules.getRegisteredModuleIds()) {
            if (modules.isEnabled(id) && !ModuleIds.CORE.equals(id)) {
                running.add(id);
            }
        }
        List<String> failed = new ArrayList<>();
        for (String id : running) {
            if (!modules.reload(id)) {
                failed.add(id);
            }
        }
        return new ReloadSummary(running.size(), failed);
    }

    String resolveId(String input) {
        String wanted = normalize(input);
        if (wanted.isEmpty()) {
            return null;
        }
        List<String> prefixes = new ArrayList<>();
        List<String> partials = new ArrayList<>();
        for (String id : modules.getRegisteredModuleIds()) {
            String name = modules.getModule(id).map(module -> normalize(module.getName())).orElse(id);
            if (id.equals(wanted) || name.equals(wanted)) {
                return id;
            }
            if (id.startsWith(wanted) || name.startsWith(wanted)) {
                prefixes.add(id);
            } else if (id.contains(wanted) || name.contains(wanted)) {
                partials.add(id);
            }
        }
        if (prefixes.size() == 1) {
            return prefixes.get(0);
        }
        return prefixes.isEmpty() && partials.size() == 1 ? partials.get(0) : null;
    }

    static Comparator<Entry> byName() {
        return Comparator.comparing((Entry entry) -> entry.name, String.CASE_INSENSITIVE_ORDER);
    }

    static Comparator<Entry> byState() {
        return Comparator.comparingInt((Entry entry) -> entry.state.ordinal()).thenComparing(byName());
    }

    private static String normalize(String input) {
        return input == null ? "" : input.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "");
    }
}
