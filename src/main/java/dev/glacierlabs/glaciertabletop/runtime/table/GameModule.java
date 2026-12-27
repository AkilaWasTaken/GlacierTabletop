package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleContext;
import dev.glacierlabs.glaciertabletop.runtime.util.DurationParser;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.function.Function;

public final class GameModule implements HubModule {
    private final String id;
    private final String name;
    private final String description;
    private final Material icon;
    private final Function<FileConfiguration, GameRules<?>> rules;
    private final Function<TableText, BoardView> view;

    public GameModule(String id, String name, String description, Material icon,
                      Function<FileConfiguration, GameRules<?>> rules, Function<TableText, BoardView> view) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.rules = rules;
        this.view = view;
    }

    GameRules<?> rules(FileConfiguration config) {
        return rules.apply(config);
    }

    BoardView view(TableText text) {
        return view.apply(text);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public Material icon() {
        return icon;
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public void enable(ModuleContext context) {
        FileConfiguration config = context.getConfiguration().get();
        ConfigurationSection messages = context.getMessages().get().getConfigurationSection("messages");
        TableText screen = new LangText(messages == null ? null : messages.getConfigurationSection("screen"));
        String shown = messages == null ? name : messages.getString("name", name);
        List<String> about = messages == null ? List.of() : messages.getStringList("description");
        List<String> rulesText = messages == null ? List.of() : messages.getStringList("rules");
        MatchSettings settings = new MatchSettings(DurationParser.seconds(config.get("turn-time"), 30),
                DurationParser.seconds(config.get("total-time"), 0), config.getBoolean("draw-offers", true));
        Material material = Material.matchMaterial(config.getString("icon", icon.name()));

        GameDefinition definition = new GameDefinition(id, shown, material == null || !material.isItem() ? icon : material,
                () -> rules(config), () -> view(screen), settings, rulesText, about, "glaciertabletop.play." + id);
        GameRegistry.register(definition);
        context.onClose(() -> GameRegistry.unregister(id));
        context.command(new GameCommand(definition, context.getCommandMessages()));
    }

    @Override
    public void disable() {
    }
}
