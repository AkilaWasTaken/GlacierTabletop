package dev.glacierlabs.glaciertabletop.runtime.modules.tables;

import dev.glacierlabs.glaciertabletop.runtime.table.GameDefinition;
import dev.glacierlabs.glaciertabletop.runtime.table.GameRegistry;
import dev.glacierlabs.glaciertabletop.runtime.table.StatsSource;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class TabletopPlaceholders extends PlaceholderExpansion {
    private final JavaPlugin plugin;
    private final TablesModule module;

    TabletopPlaceholders(JavaPlugin plugin, TablesModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public String getIdentifier() {
        return "glaciertabletop";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String key) {
        Tabletop hub = Tabletop.get().orElse(null);
        if (key == null || hub == null || !module.isAvailable()) {
            return null;
        }
        String[] parts = key.toLowerCase(Locale.ROOT).split("_");
        return switch (parts[0]) {
            case "playing" -> String.valueOf(hub.runners().stream().filter(runner -> !runner.match().finished())
                    .mapToInt(runner -> runner.match().seats().size()).sum());
            case "matches" -> String.valueOf(hub.runners().stream().filter(runner -> !runner.match().finished()).count());
            case "tables" -> String.valueOf(hub.lobby().tables(null).size());
            case "top" -> parts.length == 4 ? top(parts[1], parts[2], parts[3]) : null;
            case "game" -> player == null ? null : hub.runnerOf(player.getUniqueId())
                    .map(runner -> runner.definition().name()).orElse("");
            default -> player == null || parts.length > 2 ? null
                    : own(player.getUniqueId(), parts[0], parts.length == 2 ? parts[1] : null);
        };
    }

    private static String top(String game, String place, String part) {
        int rank;
        try {
            rank = Integer.parseInt(place);
        } catch (NumberFormatException invalid) {
            return null;
        }
        List<StatsSource.Ranked> best = Tabletop.statsSource().map(source -> source.top(game, rank)).orElse(List.of());
        boolean known = rank >= 1 && rank <= best.size();
        return switch (part) {
            case "name" -> known ? best.get(rank - 1).name() : "-";
            case "rating" -> known ? String.valueOf(best.get(rank - 1).rating()) : "-";
            case "wins" -> known ? String.valueOf(best.get(rank - 1).wins()) : "-";
            default -> null;
        };
    }

    private static String own(UUID player, String value, String game) {
        StatsSource source = Tabletop.statsSource().orElse(null);
        if (source == null || game != null && GameRegistry.get(game).isEmpty()) {
            return null;
        }
        int wins = 0;
        int losses = 0;
        int draws = 0;
        int streak = 0;
        for (GameDefinition definition : GameRegistry.all()) {
            StatsSource.Line line = game == null || game.equals(definition.id()) ? source.line(player, definition.id()) : null;
            if (line != null) {
                wins += line.wins();
                losses += line.losses();
                draws += line.draws();
                streak = Math.max(streak, line.best());
            }
        }
        return switch (value) {
            case "wins" -> String.valueOf(wins);
            case "losses" -> String.valueOf(losses);
            case "draws" -> String.valueOf(draws);
            case "played" -> String.valueOf(wins + losses + draws);
            case "streak" -> String.valueOf(streak);
            case "rating" -> game == null ? null : String.valueOf(source.rating(player, game));
            default -> null;
        };
    }
}
