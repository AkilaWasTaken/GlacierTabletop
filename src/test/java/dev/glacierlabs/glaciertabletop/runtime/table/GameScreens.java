package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.lifecycle.BuiltInModules;
import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.util.ModuleText;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class GameScreens {
    public static final List<GameModule> GAMES = BuiltInModules.GAMES;
    private static final String[] NAMES = {"Alice", "Bartholomew_16", "Cleo", "Dimitri", "Eve", "WWWWWWWWWWWWWWWW"};

    public final GameModule module;
    public final YamlConfiguration lang;
    public final Match match;
    public final BoardView view;
    public final Set<String> missing = new TreeSet<>();
    public long clock;
    private final Random random;

    public GameScreens(GameModule module, int players, long seed) {
        this.module = module;
        this.random = new Random(seed);
        YamlConfiguration config = yaml("modules/" + module.getId() + ".yml");
        this.lang = yaml("lang/en/" + module.getId() + ".yml");
        GameRules<?> rules = module.rules(config);
        this.view = module.view((key, values) -> {
            String text = lang.getString("messages.screen." + key);
            if (text == null) {
                missing.add(module.getId() + ":" + key);
                return key;
            }
            return ModuleText.fill(text, values);
        });
        List<Participant> seats = new ArrayList<>();
        for (int seat = 0; seat < Math.max(rules.minSeats(), Math.min(rules.maxSeats(), players)); seat++) {
            seats.add(new Participant(new UUID(7, seat), NAMES[seat]));
        }
        this.match = new Match("m", module.getId(), rules, seats, 100, new MatchSettings(30, 0, config.getBoolean("draw-offers")), new MatchHost() {
            @Override
            public void render() {
            }

            @Override
            public void sound(UUID player, Cue cue) {
            }

            @Override
            public void finished(MatchResultData result) {
            }

            @Override
            public long now() {
                return clock += 1000;
            }
        }, random);
    }

    public static YamlConfiguration yaml(String path) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/" + path));
    }

    public static TableText tables(Set<String> missing) {
        YamlConfiguration tables = yaml("lang/en/tables.yml");
        return (key, values) -> {
            String text = tables.getString("messages." + key);
            if (text == null) {
                missing.add("tables:" + key);
                return key;
            }
            return ModuleText.fill(text, values);
        };
    }

    public Chrome.Frame frame(int viewer, int hover) {
        return frame(viewer, hover, new Composer.Overlay(false, false, lang.getStringList("messages.rules"),
                Composer.Rematch.OPEN, false, List.of("+1,900 shards", "Rating 1016 +16")), null);
    }

    public Chrome.Frame frame(int viewer, int hover, Composer.Overlay overlay, String notice) {
        Composer.Heading heading = new Composer.Heading(lang.getString("messages.name"), "$1,000.00", List.of());
        return Composer.compose(new ViewContext(match, viewer, hover), view, heading, tables(missing), overlay, notice);
    }

    public List<Integer> actors() {
        List<Integer> seats = new ArrayList<>();
        for (int seat = 0; seat < match.seats().size(); seat++) {
            if (match.acting(seat)) {
                seats.add(seat);
            }
        }
        return seats;
    }

    public boolean clickRandomMove() {
        List<Integer> seats = actors();
        if (match.finished() || seats.isEmpty()) {
            return false;
        }
        int seat = seats.get(random.nextInt(seats.size()));
        List<Move> legal = match.legal(seat);
        Move move = legal.get(random.nextInt(legal.size()));
        UUID player = match.seats().get(seat).id();
        if (move.from() >= 0) {
            press(seat, player, move.from());
        }
        press(seat, player, move.to());
        int choice = match.choices(seat).indexOf(move);
        if (choice >= 0) {
            match.choose(player, choice);
        }
        return true;
    }

    private void press(int seat, UUID player, int cell) {
        ViewContext context = new ViewContext(match, seat, ViewContext.NO_HOVER);
        for (Hotspot spot : view.hotspots(context)) {
            if (view.target(context, spot.id()) == cell) {
                match.click(player, cell);
                return;
            }
        }
        throw new AssertionError(module.getId() + " has no hotspot for cell " + cell);
    }
}
