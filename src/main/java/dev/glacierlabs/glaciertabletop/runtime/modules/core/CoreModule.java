package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleContext;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleManager;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.util.gui.InventoryViews;

import java.util.Objects;

public final class CoreModule implements HubModule {
    private final ModuleManager modules;
    private final CommandRouter commands;

    public CoreModule(ModuleManager modules, CommandRouter commands) {
        this.modules = Objects.requireNonNull(modules, "modules");
        this.commands = Objects.requireNonNull(commands, "commands");
    }

    @Override
    public String getId() {
        return ModuleIds.CORE;
    }

    @Override
    public String getName() {
        return "Core";
    }

    @Override
    public String getDescription() {
        return "Help, module status, the module manager and reloads.";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public void enable(ModuleContext context) {
        CoreConfig config = CoreConfig.load(context.getConfiguration().get());
        CoreText lang = new CoreText(context.getMessages(), context.getText());
        ModuleAdminService administration = new ModuleAdminService(modules, commands, context.getCommandMessages());
        context.command(new GlacierTabletopCommand(context.getPlugin(), config, lang, context.getCommandMessages(),
                commands, administration));
    }

    @Override
    public void disable() {
        Platform.forEachOnline(player -> {
            if (InventoryViews.holder(player) instanceof ModulesMenu) {
                player.closeInventory();
            }
        });
    }

    @Override
    public boolean isForced() {
        return true;
    }
}
