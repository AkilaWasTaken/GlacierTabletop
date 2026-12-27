package dev.glacierlabs.glaciertabletop.runtime.commands;

import dev.glacierlabs.glaciertabletop.runtime.util.CommandLabel;
import dev.glacierlabs.glaciertabletop.runtime.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public abstract class BaseCommand implements TabExecutor {
    private final String label;
    private final CommandMessages messages;
    private final List<SubCommand> subcommands = new ArrayList<>();

    private List<String> usages = Collections.emptyList();
    private List<String> descriptions = Collections.emptyList();
    private String permission;
    private String defaultSubcommand;

    protected BaseCommand(String label, CommandMessages messages) {
        this.label = canonicalLabel(label);
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public abstract void execute(CommandSender sender, String[] arguments);

    protected List<String> completeArguments(CommandSender sender, String[] arguments) {
        return Collections.emptyList();
    }

    public final void registerSubcommand(SubCommand subcommand) {
        Objects.requireNonNull(subcommand, "subcommand");
        for (String alias : subcommand.getAliases()) {
            for (SubCommand existing : subcommands) {
                if (existing.matches(alias)) {
                    throw new IllegalArgumentException("Duplicate subcommand alias: " + alias);
                }
            }
        }
        subcommands.add(subcommand);
    }

    protected final BaseCommand withUsage(String... values) {
        List<String> normalized = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    normalized.add(usageText(value));
                }
            }
        }
        usages = Collections.unmodifiableList(normalized);
        return this;
    }

    protected final BaseCommand withDescriptions(String... values) {
        descriptions = immutableList(values);
        return this;
    }

    final void describeIfMissing(String description) {
        if (descriptions.isEmpty() && description != null && !description.trim().isEmpty()) {
            descriptions = Collections.singletonList(description.trim());
        }
    }

    protected final BaseCommand withPermission(String value) {
        permission = value;
        return this;
    }

    protected final BaseCommand withDefaultSubcommand(String alias) {
        defaultSubcommand = alias;
        return this;
    }

    @Override
    public final boolean onCommand(CommandSender sender, Command command, String usedLabel, String[] arguments) {
        return CommandLabel.with(label, usedLabel, () -> dispatch(sender, arguments));
    }

    private boolean dispatch(CommandSender sender, String[] arguments) {
        if (permission != null && !permission.isEmpty() && !sender.hasPermission(permission)) {
            messages.send(sender, "messages.no-permission", "&#E2E8F0&l✖ &#A0B4C8You don't have permission to do that.");
            return true;
        }

        if (!subcommands.isEmpty()) {
            if (arguments.length == 0) {
                SubCommand fallback = defaultSubcommand == null ? null : find(defaultSubcommand);
                if (fallback != null && permitted(sender, fallback.getPermission())) {
                    return fallback.handle(sender, new String[]{defaultSubcommand});
                }
                sendUsage(sender, true);
                return true;
            }
            SubCommand subcommand = find(arguments[0]);
            if (subcommand != null) {
                return subcommand.handle(sender, arguments);
            }
            sender.sendMessage(messages.color(messages.get("messages.usage.unknown-subcommand",
                    "&#E2E8F0&l✖ &#A0B4C8Unknown subcommand &#E2E8F0{input}&#A0B4C8.").replace("{input}", arguments[0])));
            sendUsage(sender, true);
            return true;
        }

        execute(sender, arguments);
        return true;
    }

    @Override
    public final List<String> onTabComplete(CommandSender sender, Command command,
                                             String usedLabel, String[] arguments) {
        if (permission != null && !permission.isEmpty() && !sender.hasPermission(permission)) {
            return Collections.emptyList();
        }
        if (subcommands.isEmpty()) {
            if (arguments.length == 0) {
                return Collections.emptyList();
            }
            return filterPrefix(completeArguments(sender, arguments), arguments[arguments.length - 1]);
        }
        if (arguments.length == 1) {
            List<String> values = new ArrayList<>();
            for (SubCommand subcommand : subcommands) {
                if (subcommand.getPermission() == null || sender.hasPermission(subcommand.getPermission())) {
                    values.addAll(subcommand.getAliases());
                }
            }
            return filterPrefix(values, arguments[0]);
        }
        for (SubCommand subcommand : subcommands) {
            if (subcommand.matches(arguments[0])) {
                if (subcommand.getPermission() != null
                        && !sender.hasPermission(subcommand.getPermission())) {
                    return Collections.emptyList();
                }
                return filterPrefix(subcommand.complete(sender, arguments),
                        arguments[arguments.length - 1]);
            }
        }
        return Collections.emptyList();
    }

    private SubCommand find(String alias) {
        for (SubCommand subcommand : subcommands) {
            if (subcommand.matches(alias)) {
                return subcommand;
            }
        }
        return null;
    }

    private static boolean permitted(CommandSender sender, String permission) {
        return permission == null || permission.isEmpty() || sender.hasPermission(permission);
    }

    public final String getLabel() {
        return label;
    }

    public final List<SubCommand> getSubcommands() {
        return Collections.unmodifiableList(new ArrayList<>(subcommands));
    }

    public final List<String> getUsages() {
        return usages;
    }

    public final List<String> getDescriptions() {
        return descriptions;
    }

    public final String getPermission() {
        return permission;
    }

    protected final String color(String raw) {
        return messages.color(raw);
    }

    protected final void sendUsage(CommandSender sender, boolean includeSubcommands) {
        List<UsageLine> lines = new ArrayList<>();
        for (int index = 0; index < usages.size(); index++) {
            lines.add(new UsageLine(usages.get(index), description(index)));
        }
        if (includeSubcommands) {
            for (SubCommand subcommand : subcommands) {
                if (subcommand.getPermission() != null
                        && !sender.hasPermission(subcommand.getPermission())) {
                    continue;
                }
                String usage = subcommand.getUsages().isEmpty()
                        ? label + " " + subcommand.getAliases().get(0)
                        : subcommand.getUsages().get(0);
                String description = subcommand.getDescriptions().isEmpty()
                        ? ""
                        : subcommand.getDescriptions().get(0);
                lines.add(new UsageLine(usage, description));
            }
        }

        if (lines.isEmpty()) {
            messages.send(sender, "messages.usage.fallback", "&#E2E8F0&l✖ &#A0B4C8Missing arguments. See the command help.");
            return;
        }
        if (lines.size() > 1) {
            messages.send(sender, "messages.usage.multiple-header", "&#151F2C━&#25374D━━&#647F9C━━━━━━━━━━━━━━━━━━&#25374D━━&#151F2C━");
        }
        for (UsageLine line : lines) {
            String template = messages.get(
                    lines.size() == 1 ? "messages.usage.single" : "messages.usage.list-item",
                    "&#E2E8F0/{usage}{desc}{tags}"
            );
            String descriptionPart = line.description.isEmpty() ? "" : " &#647F9C- &#94A3B8" + line.description;
            sender.sendMessage(messages.color(template
                    .replace("{usage}", line.usage)
                    .replace("{desc}", descriptionPart)
                    .replace("{tags}", "")));
        }
    }

    private String description(int index) {
        return index < descriptions.size() && descriptions.get(index) != null
                ? descriptions.get(index)
                : "";
    }

    private static List<String> filterPrefix(List<String> values, String prefix) {
        String expected = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> filtered = new ArrayList<>();
        for (String value : values) {
            if (value != null && value.toLowerCase(Locale.ROOT).startsWith(expected)) {
                filtered.add(value);
            }
        }
        return filtered;
    }

    static String usageText(String value) {
        String plain = LegacyColors.strip(value).trim();
        return plain.startsWith("/") ? plain.substring(1).trim() : plain;
    }

    private static List<String> immutableList(String... values) {
        if (values == null || values.length == 0) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(Arrays.asList(values)));
    }

    private static String canonicalLabel(String input) {
        String value = Objects.requireNonNull(input, "label").trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Command label cannot be empty");
        }
        return value;
    }

    private record UsageLine(String usage, String description) {
    }
}
