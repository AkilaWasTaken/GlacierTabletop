package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.SubCommand;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

final class StatusSubCommand extends SubCommand {
    private final Plugin plugin;
    private final CoreText lang;
    private final CommandMessages messages;
    private final ModuleAdminService administration;

    StatusSubCommand(Plugin plugin, CoreText lang, CommandMessages messages, ModuleAdminService administration) {
        super(
                messages,
                Collections.singletonList("status"),
                Collections.singletonList("glaciertabletop status [module]"),
                Collections.singletonList("Show module health, versions and errors"),
                "glaciertabletop.manage.core.status",
                false,
                1,
                2,
                0
        );
        this.plugin = plugin;
        this.lang = lang;
        this.messages = messages;
        this.administration = administration;
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        if (arguments.length == 2) {
            sendDetails(sender, arguments[1]);
            return;
        }
        List<ModuleAdminService.Entry> entries = administration.entries();
        int running = 0;
        for (ModuleAdminService.Entry entry : entries) {
            if (entry.running()) {
                running++;
            }
        }
        lang.send(sender, "status.header", "&#A0B4C8&l✦ GlacierTabletop &#647F9C» &#E2E8F0{running}&#647F9C/&#E2E8F0{total} &#94A3B8modules running",
                "{running}", String.valueOf(running), "{total}", String.valueOf(entries.size()));
        lang.send(sender, "status.environment",
                "&#94A3B8Version &#647F9C» &#E2E8F0{version} &#647F9C| &#94A3B8Server &#647F9C» &#E2E8F0{platform} &#647F9C| &#94A3B8Language &#647F9C» &#E2E8F0{locale}",
                "{version}", plugin.getDescription().getVersion(),
                "{platform}", (Platform.isFolia() ? "Folia " : "Paper ") + plugin.getServer().getBukkitVersion(),
                "{locale}", messages.getLocale());
        entries.sort(ModuleAdminService.byState());
        for (ModuleAdminService.Entry entry : entries) {
            String line = lang.color("status.module", "&#647F9C • {state} &#E2E8F0{name} &#647F9C(&#94A3B8{id}&#647F9C) &#94A3B8v{version}{required}",
                    tokens(entry));
            if (sender instanceof Player) {
                TextComponent component = new TextComponent(TextComponent.fromLegacyText(line));
                component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/glaciertabletop status " + entry.id));
                component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(
                        lang.color("status.hover", "&#94A3B8{description}\n&#A0B4C8Click &#647F9C» &#94A3B8Details", tokens(entry)))));
                ((Player) sender).spigot().sendMessage(component);
            } else {
                sender.sendMessage(line);
            }
        }
    }

    void sendDetails(CommandSender sender, String input) {
        Optional<ModuleAdminService.Entry> found = administration.entry(input);
        if (!found.isPresent()) {
            lang.send(sender, "unknown-module", "&#E2E8F0&l✖ &#A0B4C8No module matches &#E2E8F0{module}&#A0B4C8. See &#E2E8F0/glaciertabletop status&#A0B4C8.", "{module}", input);
            return;
        }
        ModuleAdminService.Entry entry = found.get();
        String[] tokens = tokens(entry);
        lang.send(sender, "status.detail-header", "&#A0B4C8&l{name} &#647F9C» {state}{required}", tokens);
        lang.send(sender, "status.description", "&#94A3B8{description}", tokens);
        lang.send(sender, "status.version", "&#94A3B8Version &#647F9C» &#E2E8F0{version} &#647F9C(&#94A3B8{id}&#647F9C)", tokens);
        List<String> labels = administration.commandsOf(entry.id);
        if (labels.isEmpty()) {
            lang.send(sender, "status.no-commands", "&#94A3B8Commands &#647F9C» &#647F9Cnone", tokens);
        } else {
            lang.send(sender, "status.commands", "&#94A3B8Commands &#647F9C» &#E2E8F0{commands}",
                    "{commands}", "/" + String.join("&#94A3B8, &#E2E8F0/", labels));
        }
        if (entry.failure != null) {
            lang.send(sender, "status.failure", "&#94A3B8Error &#647F9C» &#E2E8F0{reason}", tokens);
        }
    }

    @Override
    public List<String> complete(CommandSender sender, String[] arguments) {
        return arguments.length == 2 ? administration.ids() : Collections.emptyList();
    }

    static String stateLabel(CoreText lang, ModuleAdminService.State state) {
        switch (state) {
            case RUNNING:
                return lang.raw("status.state.running", "&#A0B4C8&l✔ &#94A3B8Running");
            case FAILED:
                return lang.raw("status.state.failed", "&#E2E8F0&l✖ &#A0B4C8Failed");
            default:
                return lang.raw("status.state.stopped", "&#94A3B8○ Stopped");
        }
    }

    static void sendResult(CoreText lang, CommandSender sender, ModuleAdminService.Result result,
                           String module, boolean nowRunning) {
        switch (result) {
            case CHANGED:
                if (nowRunning) {
                    lang.send(sender, "modules.enabled", "&#A0B4C8&l✔ &#94A3B8Enabled &#E2E8F0{module}&#A0B4C8.", "{module}", module);
                } else {
                    lang.send(sender, "modules.disabled", "&#A0B4C8&l✔ &#94A3B8Disabled &#E2E8F0{module}&#A0B4C8.", "{module}", module);
                }
                return;
            case ALREADY:
                if (nowRunning) {
                    lang.send(sender, "modules.already-enabled", "&#E2E8F0&l⚠ &#E2E8F0{module} &#A0B4C8is already running.", "{module}", module);
                } else {
                    lang.send(sender, "modules.already-disabled", "&#E2E8F0&l⚠ &#E2E8F0{module} &#A0B4C8is already off.", "{module}", module);
                }
                return;
            case REQUIRED:
                lang.send(sender, "modules.required", "&#E2E8F0&l⚠ &#E2E8F0{module} &#A0B4C8is required and always runs.", "{module}", module);
                return;
            case UNKNOWN:
                lang.send(sender, "unknown-module", "&#E2E8F0&l✖ &#A0B4C8No module matches &#E2E8F0{module}&#A0B4C8. See &#E2E8F0/glaciertabletop status&#A0B4C8.", "{module}", module);
                return;
            default:
                lang.send(sender, "modules.failed", "&#E2E8F0&l✖ &#E2E8F0{module} &#A0B4C8couldn't start. Check the console.",
                        "{module}", module);
        }
    }

    private String[] tokens(ModuleAdminService.Entry entry) {
        return new String[]{
                "{name}", entry.name,
                "{id}", entry.id,
                "{version}", entry.version,
                "{description}", entry.description,
                "{state}", stateLabel(lang, entry.state),
                "{required}", entry.required ? lang.raw("status.required", " &#647F9C(required)") : "",
                "{reason}", entry.failure == null ? "" : entry.failure
        };
    }
}
