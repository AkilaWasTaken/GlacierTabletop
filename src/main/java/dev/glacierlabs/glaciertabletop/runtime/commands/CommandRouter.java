package dev.glacierlabs.glaciertabletop.runtime.commands;

import dev.glacierlabs.glaciertabletop.runtime.util.CommandLabel;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

public final class CommandRouter {
    private final JavaPlugin plugin;
    private final CommandMessages messages;
    private final Map<String, Gateway> gateways = new LinkedHashMap<>();
    private final Map<String, RegisteredCommand> active = new LinkedHashMap<>();

    public CommandRouter(JavaPlugin plugin, CommandMessages messages) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.messages = Objects.requireNonNull(messages, "messages");
        for (String label : plugin.getDescription().getCommands().keySet()) {
            installGateway(label);
            preferWorkingAlias(label);
        }
    }

    private void preferWorkingAlias(String label) {
        PluginCommand command = plugin.getCommand(label);
        if (command == null) {
            return;
        }
        CommandLabel.defaultLabel(label, shownLabel(label, command.getAliases(),
                name -> plugin.getServer().getPluginCommand(name) == command));
    }

    static String shownLabel(String label, List<String> aliases, Predicate<String> ours) {
        if (ours.test(label)) {
            return label;
        }
        return aliases.stream().filter(ours).findFirst().orElse(label);
    }

    public synchronized void mount(String moduleId, BaseCommand handler) {
        String owner = canonical(moduleId);
        String label = handler.getLabel();
        if (active.containsKey(label)) {
            RegisteredCommand existing = active.get(label);
            throw new IllegalStateException("/" + label + " is already owned by module '"
                    + existing.getModuleId() + "'");
        }

        Gateway gateway = gateways.get(label);
        if (gateway == null) {
            gateway = installGateway(label);
        }
        PluginCommand registered = plugin.getCommand(label);
        if (registered != null) {
            handler.describeIfMissing(registered.getDescription());
        }
        gateway.setHandler(handler);
        active.put(label, new RegisteredCommand(owner, handler));
    }

    public synchronized void unmount(String moduleId, BaseCommand handler) {
        String owner = canonical(moduleId);
        String label = handler.getLabel();
        RegisteredCommand registration = active.get(label);
        if (registration == null
                || !registration.getModuleId().equals(owner)
                || registration.getHandler() != handler) {
            return;
        }

        active.remove(label);
        Gateway gateway = gateways.get(label);
        if (gateway != null) {
            gateway.setHandler(null);
        }
    }

    public synchronized void clear() {
        for (Gateway gateway : gateways.values()) {
            gateway.setHandler(null);
        }
        active.clear();
        CommandLabel.reset();
    }

    public synchronized Map<String, RegisteredCommand> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(active));
    }

    private Gateway installGateway(String input) {
        String label = canonical(input);
        Gateway existing = gateways.get(label);
        if (existing != null) {
            return existing;
        }
        PluginCommand command = plugin.getCommand(label);
        if (command == null) {
            throw new IllegalStateException("Command /" + label + " is missing from plugin.yml");
        }
        Gateway gateway = new Gateway(label, messages);
        gateways.put(label, gateway);
        command.setExecutor(gateway);
        command.setTabCompleter(gateway);
        return gateway;
    }

    private static String canonical(String value) {
        String canonical = Objects.requireNonNull(value, "moduleId").trim().toLowerCase(Locale.ROOT);
        if (canonical.isEmpty()) {
            throw new IllegalArgumentException("Module ID cannot be empty");
        }
        return canonical;
    }

    public static final class RegisteredCommand {
        private final String moduleId;
        private final BaseCommand handler;

        private RegisteredCommand(String moduleId, BaseCommand handler) {
            this.moduleId = moduleId;
            this.handler = handler;
        }

        public String getModuleId() {
            return moduleId;
        }

        public BaseCommand getHandler() {
            return handler;
        }
    }

    private static final class Gateway implements TabExecutor {
        private final String commandLabel;
        private final CommandMessages messages;
        private volatile BaseCommand handler;

        private Gateway(String commandLabel, CommandMessages messages) {
            this.commandLabel = commandLabel;
            this.messages = messages;
        }

        private void setHandler(BaseCommand handler) {
            this.handler = handler;
        }

        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] arguments) {
            BaseCommand current = handler;
            if (current == null) {
                messages.send(
                        sender,
                        "messages.module-disabled",
                        "&#E2E8F0&l✖ &#A0B4C8That command's module is currently disabled."
                );
                return true;
            }
            return current.onCommand(sender, command, label, arguments);
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command command,
                                           String alias, String[] arguments) {
            BaseCommand current = handler;
            return current == null
                    ? Collections.emptyList()
                    : current.onTabComplete(sender, command, alias, arguments);
        }
    }
}
