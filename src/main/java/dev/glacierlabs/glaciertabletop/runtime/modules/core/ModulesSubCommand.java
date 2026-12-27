package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.SubCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class ModulesSubCommand extends SubCommand {
    private static final List<String> ACTIONS = Collections.unmodifiableList(
            Arrays.asList("enable", "disable", "toggle"));

    private final Plugin plugin;
    private final CoreConfig config;
    private final CoreText lang;
    private final ModuleAdminService administration;
    private final StatusSubCommand details;
    private final CommandMessages messages;

    ModulesSubCommand(Plugin plugin, CoreConfig config, CoreText lang, CommandMessages messages,
                      ModuleAdminService administration, StatusSubCommand details) {
        super(
                messages,
                Collections.singletonList("modules"),
                Arrays.asList(
                        "glaciertabletop modules",
                        "glaciertabletop modules <enable|disable|toggle> <module|all>"
                ),
                Arrays.asList("Open the module manager", "Switch a module, or every module, on or off"),
                "glaciertabletop.manage.core.modules",
                false,
                1,
                3,
                0
        );
        this.plugin = plugin;
        this.config = config;
        this.lang = lang;
        this.administration = administration;
        this.details = details;
        this.messages = messages;
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        if (arguments.length == 1) {
            if (!(sender instanceof Player)) {
                lang.send(sender, "player-only", "&#E2E8F0&l✖ &#A0B4C8Only players can run this command.");
                return;
            }
            ModulesMenu.open(plugin, config, lang, administration, details, (Player) sender);
            return;
        }
        String action = arguments[1].toLowerCase(Locale.ROOT);
        if (arguments.length < 3 || !ACTIONS.contains(action)) {
            sendUsage(sender);
            return;
        }
        if ("all".equalsIgnoreCase(arguments[2]) && !"toggle".equals(action)) {
            bulk(sender, "enable".equals(action));
            return;
        }

        String input = arguments[2];
        String id = administration.resolveId(input);
        if (id == null) {
            StatusSubCommand.sendResult(lang, sender, ModuleAdminService.Result.UNKNOWN, input, false);
            return;
        }
        ModuleAdminService.Result result;
        switch (action) {
            case "enable":
                result = administration.enable(id);
                break;
            case "disable":
                result = administration.disable(id);
                break;
            default:
                result = administration.toggle(id);
        }
        Optional<ModuleAdminService.Entry> entry = administration.entry(id);
        String name = entry.map(value -> value.name).orElse(id);
        boolean running = entry.map(ModuleAdminService.Entry::running).orElse(false);
        StatusSubCommand.sendResult(lang, sender, result, name, running);
        if (result == ModuleAdminService.Result.FAILED && entry.isPresent() && entry.get().failure != null) {
            lang.send(sender, "status.failure", "&#94A3B8Error &#647F9C» &#E2E8F0{reason}", "{reason}", entry.get().failure);
        }
    }

    private void bulk(CommandSender sender, boolean on) {
        if (!sender.hasPermission(on ? config.enableAllPermission : config.disableAllPermission)) {
            messages.send(sender, "messages.no-permission", "&#E2E8F0&l✖ &#A0B4C8You don't have permission to do that.");
            return;
        }
        int changed = on ? administration.enableAll() : administration.disableAll();
        lang.send(sender, on ? "modules.enabled-all" : "modules.disabled-all",
                on ? "&#A0B4C8&l✔ &#94A3B8Started &#E2E8F0{count} &#A0B4C8{count|module|modules}." : "&#A0B4C8&l✔ &#94A3B8Stopped &#E2E8F0{count} &#A0B4C8{count|module|modules}.",
                "{count}", String.valueOf(changed));
    }

    @Override
    public List<String> complete(CommandSender sender, String[] arguments) {
        if (arguments.length == 2) {
            return ACTIONS;
        }
        if (arguments.length != 3) {
            return Collections.emptyList();
        }
        String action = arguments[1].toLowerCase(Locale.ROOT);
        List<String> values = new ArrayList<>();
        if ("enable".equals(action)) {
            values.addAll(administration.switchable(true));
            if (sender.hasPermission(config.enableAllPermission)) {
                values.add("all");
            }
        } else if ("disable".equals(action)) {
            values.addAll(administration.switchable(false));
            if (sender.hasPermission(config.disableAllPermission)) {
                values.add("all");
            }
        } else if ("toggle".equals(action)) {
            values.addAll(administration.switchable(true));
            values.addAll(administration.switchable(false));
        }
        Collections.sort(values);
        return values;
    }
}
