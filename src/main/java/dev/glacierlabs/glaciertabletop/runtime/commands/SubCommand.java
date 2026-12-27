package dev.glacierlabs.glaciertabletop.runtime.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public abstract class SubCommand {
    private final CommandMessages messages;
    private final List<String> aliases;
    private final List<String> usages;
    private final List<String> descriptions;
    private final String permission;
    private final boolean playerOnly;
    private final int minimumArguments;
    private final int maximumArguments;
    private final int cooldownSeconds;
    private final CommandCooldown cooldown = new CommandCooldown();

    protected SubCommand(CommandMessages messages,
                         List<String> aliases,
                         List<String> usages,
                         List<String> descriptions,
                         String permission,
                         boolean playerOnly,
                         int minimumArguments,
                         int maximumArguments,
                         int cooldownSeconds) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.aliases = immutableCopy(aliases);
        this.usages = immutableCopy(usages, true);
        this.descriptions = immutableCopy(descriptions, false);
        this.permission = permission;
        this.playerOnly = playerOnly;
        this.minimumArguments = minimumArguments;
        this.maximumArguments = maximumArguments;
        this.cooldownSeconds = Math.max(0, cooldownSeconds);
        if (this.aliases.isEmpty()) {
            throw new IllegalArgumentException("A subcommand needs at least one alias");
        }
    }

    public abstract void execute(CommandSender sender, String[] arguments);

    public List<String> complete(CommandSender sender, String[] arguments) {
        return Collections.emptyList();
    }

    final boolean matches(String input) {
        for (String alias : aliases) {
            if (alias.equalsIgnoreCase(input)) {
                return true;
            }
        }
        return false;
    }

    final boolean handle(CommandSender sender, String[] arguments) {
        if (permission != null && !permission.isEmpty() && !sender.hasPermission(permission)) {
            messages.send(sender, "messages.no-permission", "&#E2E8F0&l✖ &#A0B4C8You don't have permission to do that.");
            return true;
        }
        if (playerOnly && !(sender instanceof Player)) {
            messages.send(sender, "messages.must-be-player", "&#E2E8F0&l✖ &#A0B4C8Only players can run this command.");
            return true;
        }
        if (arguments.length < minimumArguments
                || (maximumArguments >= 0 && arguments.length > maximumArguments)) {
            sendUsage(sender);
            return true;
        }
        if (isCoolingDown(sender)) {
            return true;
        }

        execute(sender, arguments);
        return true;
    }

    public void sendUsage(CommandSender sender) {
        if (usages.isEmpty()) {
            messages.send(sender, "messages.usage.fallback", "&#E2E8F0&l✖ &#A0B4C8Missing arguments. See the command help.");
            return;
        }

        if (usages.size() > 1) {
            messages.send(sender, "messages.usage.multiple-header", "&#151F2C━&#25374D━━&#647F9C━━━━━━━━━━━━━━━━━━&#25374D━━&#151F2C━");
        }
        for (int index = 0; index < usages.size(); index++) {
            String template = messages.get(
                    usages.size() == 1 ? "messages.usage.single" : "messages.usage.list-item",
                    "&#E2E8F0/{usage}{desc}{tags}"
            );
            sender.sendMessage(messages.color(formatUsage(template, usages.get(index), index)));
        }
    }

    public List<String> getAliases() {
        return aliases;
    }

    public List<String> getUsages() {
        return usages;
    }

    public List<String> getDescriptions() {
        return descriptions;
    }

    public String getPermission() {
        return permission;
    }

    protected final String color(String raw) {
        return messages.color(raw);
    }

    private boolean isCoolingDown(CommandSender sender) {
        return cooldown.blocks(sender, cooldownSeconds, messages);
    }

    private String formatUsage(String template, String usage, int descriptionIndex) {
        String description = descriptionIndex < descriptions.size() ? descriptions.get(descriptionIndex) : "";
        String descriptionPart = description == null || description.isEmpty()
                ? ""
                : " &#647F9C- &#94A3B8" + description;
        String tags = buildTags();
        return template.replace("{usage}", usage)
                .replace("{desc}", descriptionPart)
                .replace("{tags}", tags);
    }

    private String buildTags() {
        return UsageTags.build(messages, playerOnly, cooldownSeconds);
    }

    private static List<String> immutableCopy(List<String> values) {
        return immutableCopy(values, false);
    }

    private static List<String> immutableCopy(List<String> values, boolean usage) {
        if (values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> copy = new ArrayList<>(values.size());
        for (String value : values) {
            if (value != null) {
                copy.add(usage ? BaseCommand.usageText(value) : value);
            }
        }
        return Collections.unmodifiableList(copy);
    }
}
