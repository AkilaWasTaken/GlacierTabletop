package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;

final class GlacierTabletopCommand extends BaseCommand {
    GlacierTabletopCommand(Plugin plugin, CoreConfig config, CoreText lang, CommandMessages messages,
                      CommandRouter commands, ModuleAdminService administration) {
        super("glaciertabletop", messages);
        withPermission("glaciertabletop.members.core.use");
        withDescriptions("Manage GlacierTabletop and its modules");
        withDefaultSubcommand("help");

        StatusSubCommand status = new StatusSubCommand(plugin, lang, messages, administration);
        registerSubcommand(new HelpSubCommand(config, lang, messages, commands, administration));
        registerSubcommand(new ModulesSubCommand(plugin, config, lang, messages, administration, status));
        registerSubcommand(status);
        registerSubcommand(new ReloadSubCommand(lang, messages, administration, config.cooldownSeconds));
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
    }
}
