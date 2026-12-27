package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Tabletop {
    public interface Announcer {
        void announce(Player host, GameDefinition game, long stake);
    }

    private static final long ANNOUNCE_MILLIS = 60_000;

    private record Shown(GameDefinition definition, Demo demo) {
    }

    private static volatile Tabletop active;
    private static volatile StatsSource statsSource;

    private final Plugin plugin;
    private final TableText text;
    private final Supplier<StakeService> stakes;
    private final Map<UUID, MatchRunner> byPlayer = new ConcurrentHashMap<>();
    private final Map<String, MatchRunner> runners = new ConcurrentHashMap<>();
    private final Runnable registryHook;
    private final Lobby lobby;
    private final TableSettings settings;
    private final Map<UUID, MenuSession> menus = new ConcurrentHashMap<>();
    private final Map<String, Shown> samples = new ConcurrentHashMap<>();
    private final Map<UUID, Long> announced = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastHit = new ConcurrentHashMap<>();
    private volatile Announcer announcer = (host, game, stake) -> {
    };

    private Tabletop(Plugin plugin, TableText text, Supplier<StakeService> stakes, TableSettings settings) {
        this.plugin = plugin;
        this.text = text;
        this.stakes = stakes;
        this.registryHook = GameRegistry.onRemoved(this::voidGame);
        this.settings = settings;
        this.lobby = new Lobby(this, settings.tableExpiry(), settings.inviteExpiry());
    }

    public static Tabletop open(Plugin plugin, TableText text, Supplier<StakeService> stakes, TableSettings settings) {
        Tabletop previous = active;
        if (previous != null) {
            previous.close();
        }
        Tabletop hub = new Tabletop(plugin, text, stakes, settings);
        active = hub;
        return hub;
    }

    public static Optional<Tabletop> get() {
        return Optional.ofNullable(active);
    }

    public Lobby lobby() {
        return lobby;
    }

    public void openMenu(Player player, String gameId) {
        openMenu(player, menu -> menu.show(gameId));
    }

    public void openStats(Player player) {
        openMenu(player, MenuSession::showStats);
    }

    private void openMenu(Player player, Consumer<MenuSession> page) {
        UUID id = player.getUniqueId();
        if (busy(id) || fighting(id)) {
            player.sendMessage(text.get(busy(id) ? "lobby.busy" : "lobby.fighting"));
            return;
        }
        Platform.runFor(player, () -> {
            MenuSession menu = menus.get(id);
            if (menu == null) {
                menu = new MenuSession(this, player);
                menus.put(id, menu);
                menu.open();
            }
            page.accept(menu);
        });
    }

    public Optional<MenuSession> menuOf(UUID player) {
        return Optional.ofNullable(menus.get(player));
    }

    public void closeMenu(UUID player) {
        MenuSession session = menus.remove(player);
        if (session == null) {
            return;
        }
        Player online = Bukkit.getPlayer(player);
        if (online == null) {
            session.close();
        } else {
            Platform.runFor(online, session::close, session::close);
        }
    }

    public void announcer(Announcer value) {
        announcer = value;
    }

    public void announce(Player host, GameDefinition game, long stake) {
        long now = System.currentTimeMillis();
        Long last = announced.get(host.getUniqueId());
        if (last == null || now - last >= ANNOUNCE_MILLIS) {
            announced.put(host.getUniqueId(), now);
            announcer.announce(host, game, stake);
        }
    }

    public static void statsSource(StatsSource source) {
        statsSource = source;
    }

    public static Optional<StatsSource> statsSource() {
        return Optional.ofNullable(statsSource);
    }

    Sample sample(GameDefinition definition) {
        return samples.compute(definition.id(), (id, known) -> known != null && known.definition() == definition ? known
                : new Shown(definition, new Demo(id, definition.rules().get(), definition.view()))).demo().at(System.currentTimeMillis());
    }

    public Plugin plugin() {
        return plugin;
    }

    public TableText text() {
        return text;
    }

    public StakeService stakes() {
        StakeService service = stakes.get();
        return service != null ? service : StakeService.FREE;
    }

    public boolean busy(UUID player) {
        return byPlayer.containsKey(player);
    }

    public Optional<MatchRunner> runnerOf(UUID player) {
        return Optional.ofNullable(byPlayer.get(player));
    }

    public Collection<MatchRunner> runners() {
        return List.copyOf(runners.values());
    }

    public long playing(String gameId) {
        return runners.values().stream().filter(runner -> runner.definition().id().equals(gameId)
                && !runner.match().finished()).count();
    }

    public synchronized Refusal start(GameDefinition definition, List<Player> players, long stakeEach) {
        List<UUID> seats = players.stream().map(Player::getUniqueId).toList();
        for (Player player : players) {
            if (busy(player.getUniqueId())) {
                return new Refusal("seat-busy", player.getUniqueId());
            }
            if (!player.isOnline() || player.isDead()) {
                return new Refusal("seat-away", player.getUniqueId());
            }
            if (fighting(player.getUniqueId())) {
                return new Refusal("seat-fighting", player.getUniqueId());
            }
        }
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        StakeService service = stakes();
        MatchRunner runner = new MatchRunner(this, id, definition, players, stakeEach, service);
        if (stakeEach > 0) {
            UUID broke = service.hold(id, seats, stakeEach);
            if (broke != null) {
                return new Refusal("cannot-pay", broke);
            }
        }
        for (UUID seat : seats) {
            closeMenu(seat);
        }
        runners.put(id, runner);
        for (UUID seat : seats) {
            byPlayer.put(seat, runner);
        }
        try {
            runner.begin();
        } catch (RuntimeException broken) {
            runner.shutdown();
            throw broken;
        }
        return null;
    }

    public synchronized boolean spectate(Player player, MatchRunner runner) {
        if (busy(player.getUniqueId()) || fighting(player.getUniqueId()) || runner.match().finished()) {
            return false;
        }
        closeMenu(player.getUniqueId());
        byPlayer.put(player.getUniqueId(), runner);
        runner.watch(player);
        return true;
    }

    public TableSettings settings() {
        return settings;
    }

    public boolean onScreen(UUID player) {
        return byPlayer.containsKey(player) || menus.containsKey(player);
    }

    void hit(UUID player) {
        if (settings.combatWait() > 0) {
            lastHit.put(player, System.currentTimeMillis());
        }
    }

    void forget(UUID player) {
        lastHit.remove(player);
        announced.remove(player);
    }

    public boolean fighting(UUID player) {
        Long at = lastHit.get(player);
        return at != null && System.currentTimeMillis() - at < settings.combatWait();
    }

    public void endStaked() {
        for (MatchRunner runner : runners()) {
            if (runner.match().stakeEach() > 0) {
                runner.shutdown();
            }
        }
    }

    void released(UUID player, MatchRunner runner) {
        byPlayer.remove(player, runner);
    }

    void closed(MatchRunner runner) {
        runners.remove(runner.id(), runner);
        byPlayer.values().removeIf(other -> other == runner);
    }

    private void voidGame(String gameId) {
        for (MatchRunner runner : runners()) {
            if (runner.definition().id().equals(gameId)) {
                runner.shutdown();
            }
        }
    }

    public void close() {
        registryHook.run();
        for (UUID player : List.copyOf(menus.keySet())) {
            closeMenu(player);
        }
        for (MatchRunner runner : runners()) {
            runner.shutdown();
        }
        runners.clear();
        byPlayer.clear();
        if (active == this) {
            active = null;
        }
    }
}
