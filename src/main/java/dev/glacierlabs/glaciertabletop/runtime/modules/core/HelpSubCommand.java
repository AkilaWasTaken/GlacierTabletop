package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.commands.SubCommand;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class HelpSubCommand extends SubCommand {
    private final CoreConfig.Help settings;
    private final CoreText lang;
    private final CommandRouter commands;
    private final ModuleAdminService administration;

    HelpSubCommand(CoreConfig config, CoreText lang, CommandMessages messages, CommandRouter commands,
                   ModuleAdminService administration) {
        super(
                messages,
                Collections.singletonList("help"),
                Collections.singletonList("glaciertabletop help [module] [page]"),
                Collections.singletonList("List the commands you can use, optionally for one module"),
                "glaciertabletop.members.core.help",
                false,
                1,
                3,
                0
        );
        this.settings = config.help;
        this.lang = lang;
        this.commands = commands;
        this.administration = administration;
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        String module = null;
        int page = 1;
        if (arguments.length >= 2) {
            Integer number = parse(arguments[1]);
            if (number != null) {
                page = number;
            } else {
                module = administration.resolveId(arguments[1]);
                if (module == null) {
                    lang.send(sender, "unknown-module", "&#E2E8F0&l✖ &#A0B4C8No module matches &#E2E8F0{module}&#A0B4C8. See &#E2E8F0/glaciertabletop status&#A0B4C8.", "{module}", arguments[1]);
                    return;
                }
                if (arguments.length == 3 && parse(arguments[2]) != null) {
                    page = parse(arguments[2]);
                }
            }
        }

        List<List<Line>> blocks = blocks(sender, module);
        if (blocks.isEmpty()) {
            lang.send(sender, "help.empty", "&#E2E8F0&l✖ &#A0B4C8No commands available.");
            return;
        }
        int pages = Math.max(1, (blocks.size() + settings.perPage - 1) / settings.perPage);
        int selected = Math.max(1, Math.min(page, pages));
        String moduleName = module == null ? "" : administration.entry(module).map(entry -> entry.name).orElse(module);

        lang.send(sender, module == null ? "help.header" : "help.header-module",
                module == null ? "&#A0B4C8&l✦ GlacierTabletop &#647F9C» &#E2E8F0Help" : "&#A0B4C8&l✦ GlacierTabletop &#647F9C» &#E2E8F0{module} &#94A3B8Help",
                "{module}", moduleName, "{page}", String.valueOf(selected), "{pages}", String.valueOf(pages));
        int start = (selected - 1) * settings.perPage;
        for (int index = start; index < Math.min(start + settings.perPage, blocks.size()); index++) {
            for (Line line : blocks.get(index)) {
                send(sender, line);
            }
        }
        sendFooter(sender, module, selected, pages);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] arguments) {
        if (arguments.length == 2) {
            Set<String> values = new LinkedHashSet<>();
            for (CommandRouter.RegisteredCommand registered : commands.snapshot().values()) {
                values.add(registered.getModuleId());
            }
            List<String> sorted = new ArrayList<>(values);
            Collections.sort(sorted);
            sorted.addAll(pageNumbers(blocks(sender, null).size()));
            return sorted;
        }
        if (arguments.length == 3) {
            String module = administration.resolveId(arguments[1]);
            return module == null ? Collections.emptyList() : pageNumbers(blocks(sender, module).size());
        }
        return Collections.emptyList();
    }

    private List<String> pageNumbers(int blocks) {
        int pages = Math.max(1, (blocks + settings.perPage - 1) / settings.perPage);
        List<String> numbers = new ArrayList<>(pages);
        for (int page = 1; page <= pages; page++) {
            numbers.add(String.valueOf(page));
        }
        return numbers;
    }

    private List<List<Line>> blocks(CommandSender sender, String module) {
        List<Map.Entry<String, CommandRouter.RegisteredCommand>> entries = new ArrayList<>(commands.snapshot().entrySet());
        entries.sort((left, right) -> {
            int byModule = left.getValue().getModuleId().compareToIgnoreCase(right.getValue().getModuleId());
            return byModule != 0 ? byModule : left.getKey().compareToIgnoreCase(right.getKey());
        });
        List<List<Line>> blocks = new ArrayList<>();
        for (Map.Entry<String, CommandRouter.RegisteredCommand> entry : entries) {
            CommandRouter.RegisteredCommand registered = entry.getValue();
            if (module != null && !registered.getModuleId().equalsIgnoreCase(module)) {
                continue;
            }
            BaseCommand command = registered.getHandler();
            if (!permitted(sender, command.getPermission())) {
                continue;
            }
            List<SubCommand> visible = new ArrayList<>();
            for (SubCommand subcommand : command.getSubcommands()) {
                if (permitted(sender, subcommand.getPermission())) {
                    visible.add(subcommand);
                }
            }
            if (!command.getSubcommands().isEmpty() && visible.isEmpty()) {
                continue;
            }
            blocks.add(block(entry.getKey(), command, visible));
        }
        return blocks;
    }

    private List<Line> block(String label, BaseCommand command, List<SubCommand> subcommands) {
        List<Line> lines = new ArrayList<>();
        String description = command.getDescriptions().isEmpty() ? "" : command.getDescriptions().get(0);
        String descriptionPart = subcommands.isEmpty() && !description.isEmpty()
                ? lang.raw("help.command-description", " &#647F9C» &#94A3B8{description}", "{description}", description)
                : "";
        String suggestion = "/" + label + " ";
        lines.add(new Line(lang.color("help.command", "&#E2E8F0/{label}{description}",
                "{label}", label, "{description}", descriptionPart), suggestion));

        if (subcommands.isEmpty()) {
            if (settings.showUsage && !command.getUsages().isEmpty()) {
                String usage = trimLabel(label, command.getUsages().get(0));
                if (!usage.isEmpty()) {
                    lines.add(usage(label, usage));
                }
            }
            return lines;
        }
        Set<String> seen = new HashSet<>();
        for (SubCommand subcommand : subcommands) {
            String name = subcommand.getAliases().get(0);
            if (!seen.add(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            String subDescription = subcommand.getDescriptions().isEmpty() ? "" : subcommand.getDescriptions().get(0);
            String aliases = settings.showAliases && subcommand.getAliases().size() > 1
                    ? lang.raw("help.aliases", " &#647F9C(&#94A3B8{aliases}&#647F9C)", "{aliases}",
                            String.join(", ", subcommand.getAliases().subList(1, subcommand.getAliases().size())))
                    : "";
            lines.add(new Line(lang.color("help.subcommand", "&#647F9C • &#E2E8F0{sub} &#647F9C» &#94A3B8{description}{aliases}",
                    "{sub}", name, "{description}", subDescription, "{aliases}", aliases),
                    "/" + label + " " + name + " "));
            if (settings.showUsage && !subcommand.getUsages().isEmpty()) {
                String usage = trimLabel(label, subcommand.getUsages().get(0));
                if (!usage.isEmpty() && !usage.equalsIgnoreCase(name)) {
                    lines.add(usage(label, usage));
                }
            }
        }
        return lines;
    }

    private Line usage(String label, String usage) {
        return new Line(lang.color("help.usage", "&#647F9C   ↳ &#94A3B8/{label} {usage}", "{label}", label, "{usage}", usage),
                "/" + label + " " + firstLiteralWords(usage));
    }

    private void send(CommandSender sender, Line line) {
        if (!settings.clickable || !(sender instanceof Player) || line.suggestion == null) {
            sender.sendMessage(line.text);
            return;
        }
        TextComponent component = new TextComponent(TextComponent.fromLegacyText(line.text));
        component.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, line.suggestion));
        component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(
                lang.color("help.hover", "&#A0B4C8Click &#647F9C» &#94A3B8Paste &#E2E8F0{command}", "{command}", line.suggestion.trim()))));
        ((Player) sender).spigot().sendMessage(component);
    }

    private void sendFooter(CommandSender sender, String module, int page, int pages) {
        String prefix = "/glaciertabletop help " + (module == null ? "" : module + " ");
        String previous = page > 1 ? lang.raw("help.previous", "&#A0B4C8« Previous") : lang.raw("help.previous-none", "&#647F9C« Previous");
        String next = page < pages ? lang.raw("help.next", "&#A0B4C8Next »") : lang.raw("help.next-none", "&#647F9CNext »");
        String middle = lang.raw("help.page", " &#647F9C─── &#94A3B8Page &#E2E8F0{page}&#647F9C/&#E2E8F0{pages} &#647F9C─── ",
                "{page}", String.valueOf(page), "{pages}", String.valueOf(pages));
        if (!(sender instanceof Player)) {
            sender.sendMessage(lang.colorRaw(previous + middle + next));
            return;
        }
        List<BaseComponent> parts = new ArrayList<>();
        Collections.addAll(parts, link(previous, page > 1 ? prefix + (page - 1) : null, page - 1));
        Collections.addAll(parts, TextComponent.fromLegacyText(lang.colorRaw(middle)));
        Collections.addAll(parts, link(next, page < pages ? prefix + (page + 1) : null, page + 1));
        ((Player) sender).spigot().sendMessage(parts.toArray(new BaseComponent[0]));
    }

    private BaseComponent[] link(String raw, String command, int target) {
        BaseComponent[] components = TextComponent.fromLegacyText(lang.colorRaw(raw));
        if (command == null) {
            return components;
        }
        BaseComponent[] hover = TextComponent.fromLegacyText(
                lang.color("help.page-hover", "&#A0B4C8Click &#647F9C» &#94A3B8Open page &#E2E8F0{page}", "{page}", String.valueOf(target)));
        for (BaseComponent component : components) {
            component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
            component.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover));
        }
        return components;
    }

    private static String firstLiteralWords(String usage) {
        StringBuilder literal = new StringBuilder();
        for (String word : usage.split(" ")) {
            if (word.isEmpty() || word.startsWith("<") || word.startsWith("[")) {
                break;
            }
            literal.append(word).append(' ');
        }
        return literal.toString();
    }

    private static String trimLabel(String label, String usage) {
        String clean = usage == null ? "" : usage.trim();
        if (clean.startsWith("/")) {
            clean = clean.substring(1);
        }
        if (clean.equalsIgnoreCase(label)) {
            return "";
        }
        String prefix = label + " ";
        return clean.regionMatches(true, 0, prefix, 0, prefix.length()) ? clean.substring(prefix.length()) : clean;
    }

    private static boolean permitted(CommandSender sender, String permission) {
        return permission == null || permission.isEmpty() || sender.hasPermission(permission);
    }

    private static Integer parse(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static final class Line {
        private final String text;
        private final String suggestion;

        private Line(String text, String suggestion) {
            this.text = text;
            this.suggestion = suggestion;
        }
    }
}
