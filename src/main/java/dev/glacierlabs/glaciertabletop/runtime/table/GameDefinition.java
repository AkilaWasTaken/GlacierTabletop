package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import org.bukkit.Material;

import java.util.List;
import java.util.function.Supplier;

public record GameDefinition(String id, String name, Material icon, Supplier<GameRules<?>> rules,
                             Supplier<BoardView> view, MatchSettings settings, List<String> rulesText,
                             List<String> description, String permission) {
    public GameDefinition {
        rulesText = List.copyOf(rulesText);
        description = List.copyOf(description);
    }
}
