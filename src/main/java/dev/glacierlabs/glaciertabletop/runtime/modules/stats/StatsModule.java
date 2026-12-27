package dev.glacierlabs.glaciertabletop.runtime.modules.stats;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.api.event.GlacierTabletopMatchEndEvent;
import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleContext;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.storage.DataStore;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;
import dev.glacierlabs.glaciertabletop.runtime.table.GameDefinition;
import dev.glacierlabs.glaciertabletop.runtime.table.GameRegistry;
import dev.glacierlabs.glaciertabletop.runtime.table.StatsSource;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import dev.glacierlabs.glaciertabletop.runtime.util.ModuleText;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class StatsModule implements HubModule, Listener {
    static final String COLLECTION = "stats";
    static final String RESULTS = "results";
    private static final int UUID_LENGTH = 36;
    private static final int TOP = 100;
    private final Map<String, Record> records = new ConcurrentHashMap<>();
    private final Map<String, List<StatsSource.Ranked>> best = new ConcurrentHashMap<>();
    private final List<GlacierTabletopMatchEndEvent> waiting = new ArrayList<>();
    private ModuleContext context;
    private ModuleText text;
    private int kFactor;
    private int startRating;
    private String server;
    private boolean loaded;

    static final class Record {
        String name = "";
        int wins;
        int losses;
        int draws;
        int rating;
        int streak;
        int best;

        Map<String, Object> save(String id) {
            Map<String, Object> out = new HashMap<>();
            out.put("id", id);
            out.put("name", name);
            out.put("wins", wins);
            out.put("losses", losses);
            out.put("draws", draws);
            out.put("rating", rating);
            out.put("streak", streak);
            out.put("best", best);
            return out;
        }

        int played() {
            return wins + losses + draws;
        }
    }

    @Override
    public String getId() {
        return ModuleIds.STATS;
    }

    @Override
    public String getName() {
        return "Stats";
    }

    @Override
    public String getDescription() {
        return "Wins, losses, draws, streaks and a rating for every game.";
    }

    @Override
    public Material icon() {
        return Material.WRITABLE_BOOK;
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public void enable(ModuleContext context) {
        this.context = context;
        this.text = new ModuleText(context.getMessages(), context.getText());
        kFactor = Math.max(1, context.getConfiguration().get().getInt("rating.k-factor", 32));
        startRating = context.getConfiguration().get().getInt("rating.start", 1000);
        server = ServerIdentity.of(context.getPlugin().getDataFolder());
        loaded = false;
        context.async(() -> {
            load();
            Platform.runGlobal(this::loaded);
        });
        context.listen(this);
        Tabletop.statsSource(new Source());
        context.onClose(() -> Tabletop.statsSource(null));
        context.command(new StatsCommand(context.getCommandMessages(), this));
    }

    @Override
    public void disable() {
        records.clear();
        best.clear();
        waiting.clear();
    }

    private final class Source implements StatsSource {
        @Override
        public Line line(UUID player, String game) {
            Record record = records.get(player + ":" + game);
            return record == null ? null : new Line(record.wins, record.losses, record.draws, record.rating, record.best);
        }

        @Override
        public int rating(UUID player, String game) {
            Record record = records.get(player + ":" + game);
            return record == null ? startRating : record.rating;
        }

        @Override
        public List<Ranked> top(String game, int limit) {
            List<Ranked> ranked = best.computeIfAbsent(game, StatsModule.this::rank);
            return ranked.subList(0, Math.max(0, Math.min(limit, ranked.size())));
        }
    }

    private void load() {
        if (context.getStorage().isShared()) {
            addUnfinished(context.getStorage(), server, startRating, context.getPlugin().getLogger());
        }
        for (Map<String, Object> row : context.getStorage().loadAll(COLLECTION)) {
            Object id = row.get("id");
            if (id == null || id.toString().indexOf(':') != UUID_LENGTH) {
                continue;
            }
            records.put(id.toString(), read(row, startRating));
        }
    }

    private static Record read(Map<String, Object> row, int startRating) {
        Record record = new Record();
        record.wins = number(row.get("wins"));
        record.losses = number(row.get("losses"));
        record.draws = number(row.get("draws"));
        record.rating = row.containsKey("rating") ? number(row.get("rating")) : startRating;
        record.streak = number(row.get("streak"));
        record.best = number(row.get("best"));
        record.name = row.get("name") == null ? "" : row.get("name").toString();
        return record;
    }

    private void loaded() {
        loaded = true;
        best.clear();
        List<GlacierTabletopMatchEndEvent> held = List.copyOf(waiting);
        waiting.clear();
        held.forEach(this::onEnd);
    }

    private List<StatsSource.Ranked> rank(String game) {
        String suffix = ":" + game;
        return records.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(suffix) && entry.getValue().played() > 0)
                .sorted(Comparator.comparingInt((Map.Entry<String, Record> entry) -> -entry.getValue().rating)
                        .thenComparingInt(entry -> -entry.getValue().wins).thenComparing(Map.Entry::getKey))
                .limit(TOP)
                .map(entry -> new StatsSource.Ranked(nameOf(entry.getKey(), entry.getValue()), entry.getValue().rating,
                        entry.getValue().wins))
                .toList();
    }

    private static String nameOf(String key, Record record) {
        if (record.name.isEmpty()) {
            String name = Bukkit.getOfflinePlayer(UUID.fromString(key.substring(0, UUID_LENGTH))).getName();
            record.name = name == null ? "?" : name;
        }
        return record.name;
    }

    private static int number(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private Record record(UUID player, String game) {
        Record record = records.computeIfAbsent(player + ":" + game, key -> {
            Record fresh = new Record();
            fresh.rating = startRating;
            return fresh;
        });
        Player online = Bukkit.getPlayer(player);
        if (online != null) {
            record.name = online.getName();
        }
        return record;
    }

    @EventHandler
    public void onEnd(GlacierTabletopMatchEndEvent event) {
        if (event.isVoided() || event.getPlayers().size() < 2) {
            return;
        }
        if (!loaded) {
            waiting.add(event);
            return;
        }
        String game = event.getGameId();
        List<UUID> players = event.getPlayers();
        Map<UUID, Integer> ratings = new LinkedHashMap<>();
        players.forEach(player -> ratings.put(player, record(player, game).rating));
        Map<UUID, Integer> changes = Elo.changes(ratings, event.getWinner(), kFactor);
        DataStore store = context.getStorage();
        for (UUID player : players) {
            Record record = record(player, game);
            int change = changes.getOrDefault(player, 0);
            double score = event.isDraw() ? 0.5 : player.equals(event.getWinner()) ? 1 : 0;
            count(record, change, score);
            String id = player + ":" + game;
            if (store.isShared()) {
                String key = UUID.randomUUID().toString();
                Map<String, Object> result = Map.of("id", key, "row", id, "name", record.name, "change", change,
                        "score", score, ServerIdentity.FIELD, server);
                store.save(RESULTS, key, result);
                context.async(() -> {
                    records.put(id, addToStored(store, result, startRating));
                    best.remove(game);
                });
            } else {
                store.save(COLLECTION, id, record.save(id));
            }
            tell(player, change);
        }
        best.remove(game);
    }

    static Record addToStored(DataStore store, Map<String, Object> result, int startRating) {
        String id = result.get("row").toString();
        Record record = read(store.load(COLLECTION, id).orElse(Map.of()), startRating);
        record.name = String.valueOf(result.get("name"));
        count(record, number(result.get("change")), ((Number) result.get("score")).doubleValue());
        store.save(COLLECTION, id, record.save(id));
        store.delete(RESULTS, result.get("id").toString());
        return record;
    }

    static void addUnfinished(DataStore store, String server, int startRating, Logger logger) {
        for (Map<String, Object> result : store.loadAll(RESULTS)) {
            if (!ServerIdentity.owns(result.get(ServerIdentity.FIELD), server)) {
                continue;
            }
            try {
                addToStored(store, result, startRating);
            } catch (RuntimeException broken) {
                logger.log(Level.WARNING, "Could not add the saved match result " + result.get("id") + ".", broken);
            }
        }
    }

    private static void count(Record record, int change, double score) {
        record.rating += change;
        if (score == 1) {
            record.wins++;
            record.streak = Math.max(1, record.streak + 1);
            record.best = Math.max(record.best, record.streak);
        } else if (score == 0) {
            record.losses++;
            record.streak = 0;
        } else {
            record.draws++;
        }
    }

    private void tell(UUID player, int change) {
        Player online = Bukkit.getPlayer(player);
        if (online != null) {
            text.send(online, change >= 0 ? "rating-up" : "rating-down", "{change}", String.valueOf(Math.abs(change)));
        }
    }

    private String[] values(Record record) {
        int rate = record.played() == 0 ? 0 : Math.round(100f * record.wins / record.played());
        return new String[]{"{wins}", String.valueOf(record.wins), "{losses}", String.valueOf(record.losses),
                "{draws}", String.valueOf(record.draws), "{rate}", rate + "%", "{rating}", String.valueOf(record.rating),
                "{streak}", String.valueOf(record.streak), "{best}", String.valueOf(record.best)};
    }

    void show(CommandSender sender, OfflinePlayer target, String gameFilter) {
        String name = target.getName() == null ? target.getUniqueId().toString() : target.getName();
        text.send(sender, "header", "{player}", name);
        boolean any = false;
        for (GameDefinition game : GameRegistry.all()) {
            if (gameFilter != null && !game.id().equals(gameFilter)) {
                continue;
            }
            Record record = records.get(target.getUniqueId() + ":" + game.id());
            if (record == null || record.played() == 0) {
                continue;
            }
            any = true;
            List<String> values = new ArrayList<>(List.of("{game}", game.name()));
            values.addAll(List.of(values(record)));
            text.send(sender, "line", values.toArray(new String[0]));
        }
        if (!any) {
            text.send(sender, "none");
        }
    }

    ModuleText text() {
        return text;
    }

    static final class StatsCommand extends BaseCommand {
        private final StatsModule module;

        StatsCommand(CommandMessages messages, StatsModule module) {
            super("tabletopstats", messages);
            this.module = module;
            withPermission("glaciertabletop.members.stats.use");
            withUsage("tabletopstats [player] [game]");
            withDescriptions("See wins, losses and ratings");
        }

        @Override
        protected List<String> completeArguments(CommandSender sender, String[] arguments) {
            List<String> out = new ArrayList<>();

            if (arguments.length == 1) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (!(sender instanceof Player viewer) || viewer.canSee(online)) {
                        out.add(online.getName());
                    }
                }
            } else if (arguments.length == 2) {
                GameRegistry.all().forEach(game -> out.add(game.id()));
            }

            return out;
        }

        @Override
        public void execute(CommandSender sender, String[] arguments) {
            OfflinePlayer target;
            if (arguments.length > 0) {
                target = Bukkit.getOfflinePlayerIfCached(arguments[0]);
                if (target == null) {
                    module.text().send(sender, "unknown-player", "{player}", arguments[0]);
                    return;
                }
            } else if (sender instanceof Player player) {
                Optional<Tabletop> hub = Tabletop.get();
                if (hub.isPresent() && !hub.get().busy(player.getUniqueId())) {
                    hub.get().openStats(player);
                    return;
                }
                target = player;
            } else {
                module.text().send(sender, "usage");
                return;
            }
            String game = arguments.length > 1 ? arguments[1].toLowerCase(Locale.ROOT) : null;
            if (game != null && GameRegistry.get(game).isEmpty()) {
                module.text().send(sender, "unknown-game", "{game}", arguments[1]);
                return;
            }
            module.show(sender, target, game);
        }
    }
}
