package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.SubCommand;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class ReloadSubCommand extends SubCommand {
    private final CoreText lang;
    private final ModuleAdminService administration;

    ReloadSubCommand(CoreText lang, CommandMessages messages, ModuleAdminService administration, int cooldown) {
        super(
                messages,
                Collections.singletonList("reload"),
                Collections.singletonList("glaciertabletop reload <module|all>"),
                Collections.singletonList("Reload a module, or settings, languages and every module"),
                "glaciertabletop.manage.core.reload",
                false,
                2,
                2,
                cooldown
        );
        this.lang = lang;
        this.administration = administration;
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        if ("all".equalsIgnoreCase(arguments[1])) {
            ModuleAdminService.ReloadSummary summary = administration.reloadAll();
            if (summary.failed.isEmpty()) {
                lang.send(sender, "reload.all", "&#A0B4C8&l✔ &#94A3B8Reloaded settings, language files and &#E2E8F0{count} &#A0B4C8{count|module|modules}.",
                        "{count}", String.valueOf(summary.attempted));
            } else {
                lang.send(sender, "reload.partial", "&#E2E8F0&l⚠ &#A0B4C8Reloaded, but these modules failed &#647F9C» &#E2E8F0{modules}",
                        "{modules}", String.join(", ", summary.failed));
            }
            return;
        }

        String input = arguments[1];
        String id = administration.resolveId(input);
        String name = administration.entry(input).map(entry -> entry.name).orElse(input);
        switch (id == null ? ModuleAdminService.Result.UNKNOWN : administration.reload(id)) {
            case CHANGED:
                lang.send(sender, "reload.success", "&#A0B4C8&l✔ &#94A3B8Reloaded &#E2E8F0{module}&#A0B4C8.", "{module}", name);
                return;
            case ALREADY:
                lang.send(sender, "reload.disabled", "&#E2E8F0&l⚠ &#E2E8F0{module} &#A0B4C8is off. Turn it on to load its configuration.",
                        "{module}", name);
                return;
            case REQUIRED:
                lang.send(sender, "reload.required", "&#E2E8F0&l⚠ &#A0B4C8Core can only be reloaded by restarting the server.");
                return;
            case UNKNOWN:
                lang.send(sender, "unknown-module", "&#E2E8F0&l✖ &#A0B4C8No module matches &#E2E8F0{module}&#A0B4C8. See &#E2E8F0/glaciertabletop status&#A0B4C8.", "{module}", input);
                return;
            default:
                lang.send(sender, "reload.failed", "&#E2E8F0&l✖ &#A0B4C8Couldn't reload &#E2E8F0{module}&#A0B4C8. Check the console.",
                        "{module}", name);
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] arguments) {
        if (arguments.length != 2) {
            return Collections.emptyList();
        }
        List<String> values = new ArrayList<>();
        values.add("all");
        values.addAll(administration.switchable(false));
        return values;
    }
}
