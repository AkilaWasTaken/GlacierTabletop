package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.platform.ScheduledTask;
import dev.glacierlabs.glaciertabletop.runtime.util.LegacyColors;
import dev.glacierlabs.glaciertabletop.runtime.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

public final class MenuSession {
    private static final double CHALLENGE_RANGE = 24;
    private static final long CLICK_GAP = 150;
    private static final long NOTICE_MILLIS = 3000;
    private static final int SETTLE_POLLS = 3;
    private static final long[] CHIP_STEPS = {1, 5, 10, 50, 100};

    private final Tabletop hub;
    private final Player player;
    private final Screen screen;
    private final Location origin;
    private final Map<UUID, ItemStack> heads = new HashMap<>();
    private final Map<String, int[]> seatCounts = new HashMap<>();
    private final List<String> tableIds = new ArrayList<>();
    private final List<MatchRunner> watchable = new ArrayList<>();
    private final List<Player> nearby = new ArrayList<>();
    private ScheduledTask poll = ScheduledTask.NONE;
    private MenuView.Tab tab = MenuView.Tab.GAMES;
    private String game;
    private String featured;
    private int settled;
    private Invites.Invite invite;
    private List<Long> chips = List.of(0L);
    private int chip;
    private boolean rules;
    private final int[] pages = new int[2];
    private int hover = ViewContext.NO_HOVER;
    private String notice;
    private long noticeUntil;
    private long lastClick;
    private int ticks;
    private boolean closed;

    MenuSession(Tabletop hub, Player player) {
        this.hub = hub;
        this.player = player;
        Screen.face(player);
        this.origin = player.getLocation();
        this.screen = new Screen(hub.plugin(), player, Screen.planeFor(player));
    }

    void open() {
        lastClick = System.currentTimeMillis();
        say("menu-screen.hint");
        poll = Platform.scheduler().runForTimer(player, this::poll, 2L, 2L);
        Sounds.play(player, "BLOCK_AMETHYST_BLOCK_CHIME", 1.4F);
    }

    public boolean owns(Entity entity) {
        return screen.owns(entity);
    }

    void showStats() {
        show(MenuView.Tab.RECORD, null);
    }

    void show(String gameId) {
        show(MenuView.Tab.GAMES, gameId);
    }

    private void show(MenuView.Tab next, String gameId) {
        tab = next;
        game = gameId;
        featured = gameId != null ? gameId : featured;
        rules = false;
        chip = 0;
        Arrays.fill(pages, 0);
        draw();
    }

    private void poll() {
        if (closed) {
            return;
        }
        if (!player.isOnline() || player.isDead() || Screen.left(player, origin)) {
            hub.closeMenu(player.getUniqueId());
            return;
        }
        int now = screen.look().orElse(ViewContext.NO_HOVER);
        boolean refresh = ++ticks % 10 == 0;
        if (noticeUntil != 0 && System.currentTimeMillis() > noticeUntil) {
            noticeUntil = 0;
            notice = null;
            refresh = true;
        }
        if (now != hover) {
            if (now != ViewContext.NO_HOVER) {
                Sounds.play(player, "BLOCK_NOTE_BLOCK_HAT", 1.8F);
            }
            hover = now;
            settled = 0;
            refresh = true;
        }
        if (++settled == SETTLE_POLLS) {
            String next = lookedAt();
            if (next != null && !next.equals(featured)) {
                featured = next;
                refresh = true;
            }
        }
        if (refresh) {
            draw();
        }
    }

    private String lookedAt() {
        if (hover >= MenuView.GAME && hover < MenuView.JOIN) {
            List<GameDefinition> games = games();
            return hover - MenuView.GAME < games.size() ? games.get(hover - MenuView.GAME).id() : null;
        }
        if (tab == MenuView.Tab.TABLES && hover >= MenuView.JOIN && hover - MenuView.JOIN < tableIds.size()) {
            String id = tableIds.get(hover - MenuView.JOIN);
            return hub.lobby().tables(null).stream().filter(table -> table.id().equals(id)).map(OpenTable::gameId).findFirst().orElse(null);
        }
        if (tab == MenuView.Tab.TABLES && hover >= MenuView.WATCH && hover - MenuView.WATCH < watchable.size()) {
            return watchable.get(hover - MenuView.WATCH).definition().id();
        }
        return null;
    }

    private void say(String key, String... values) {
        notice = LegacyColors.strip(hub.text().get(key, values));
        noticeUntil = System.currentTimeMillis() + NOTICE_MILLIS;
    }

    private void fail(String reason) {
        fail(Refusal.of(reason), "");
    }

    private void fail(Refusal refusal, String name) {
        notice = LegacyColors.strip(GameCommand.describe(player, hub, refusal, name));
        noticeUntil = System.currentTimeMillis() + NOTICE_MILLIS;
        Sounds.play(player, "BLOCK_NOTE_BLOCK_BASS", 0.7F);
    }

    public void click() {
        long now = System.currentTimeMillis();
        if (closed || now - lastClick < CLICK_GAP) {
            return;
        }
        lastClick = now;
        OptionalInt look = screen.look();
        if (look.isEmpty()) {
            return;
        }
        Sounds.play(player, "UI_BUTTON_CLICK", 1.4F);
        if (press(look.getAsInt())) {
            draw();
        }
    }

    private boolean press(int id) {
        if (id == MenuView.CLOSE) {
            hub.closeMenu(player.getUniqueId());
            return false;
        }
        if (id == MenuView.BACK) {
            show(null);
            return false;
        }
        if (id == MenuView.ACCEPT || id == MenuView.DECLINE) {
            return answer(id == MenuView.ACCEPT);
        }
        if (id >= MenuView.TAB) {
            show(MenuView.Tab.values()[Math.min(id - MenuView.TAB, MenuView.Tab.values().length - 1)], null);
            return false;
        }
        if (id >= MenuView.MORE) {
            pages[id - MenuView.MORE]++;
            return true;
        }
        if (id >= MenuView.GAME && id < MenuView.JOIN) {
            return pick(id - MenuView.GAME);
        }
        if (id >= MenuView.JOIN && id < MenuView.WATCH) {
            return join(id - MenuView.JOIN);
        }
        if (id >= MenuView.WATCH && id < MenuView.CHIP) {
            return watch(id - MenuView.WATCH);
        }
        GameDefinition definition = GameRegistry.get(game).orElse(null);
        if (definition == null) {
            show(null);
            return false;
        }
        if (id == MenuView.RULES) {
            rules = !rules;
            Sounds.play(player, "ITEM_BOOK_PAGE_TURN", 1.0F);
        } else if (id == MenuView.OPEN) {
            table(definition);
        } else if (id == MenuView.START) {
            Refusal refusal = hub.lobby().startNow(player);
            if (refusal == null) {
                return false;
            }
            fail(refusal, "");
        } else if (id >= MenuView.CHALLENGE) {
            challenge(definition, id - MenuView.CHALLENGE);
        } else if (id >= MenuView.CHIP) {
            chip = Math.min(id - MenuView.CHIP, chips.size() - 1);
        }
        return true;
    }

    private boolean answer(boolean accept) {
        if (invite == null) {
            return true;
        }
        Player from = Bukkit.getPlayer(invite.from());
        if (accept) {
            Refusal refusal = from == null ? Refusal.of("inviter-gone") : hub.lobby().accept(player, from);
            if (refusal == null) {
                return false;
            }
            fail(refusal, invite.fromName());
            return true;
        }
        hub.lobby().deny(player, invite.from());
        if (from != null) {
            from.sendMessage(hub.text().get("lobby.was-denied", "{player}", player.getName()));
        }
        say("lobby.denied");
        return true;
    }

    private boolean pick(int index) {
        List<GameDefinition> games = games();
        if (index >= games.size()) {
            return true;
        }
        GameDefinition definition = games.get(index);
        if (tab == MenuView.Tab.RECORD) {
            featured = definition.id();
            return true;
        }
        if (!player.hasPermission(definition.permission())) {
            fail("no-permission");
            return true;
        }
        show(definition.id());
        return false;
    }

    private boolean join(int index) {
        if (index >= tableIds.size()) {
            return true;
        }
        String tableId = tableIds.get(index);
        if (hub.lobby().seatedAt(player.getUniqueId()).filter(table -> table.id().equals(tableId)).isPresent()) {
            hub.lobby().standUp(player.getUniqueId());
            say("menu-screen.stood-up");
            return true;
        }
        Refusal refusal = hub.lobby().take(player, tableId);
        if (refusal != null) {
            fail(refusal, "");
        } else if (hub.busy(player.getUniqueId())) {
            return false;
        } else {
            Sounds.play(player, "BLOCK_NOTE_BLOCK_CHIME", 1.2F);
            say("menu-screen.seated");
        }
        return true;
    }

    private boolean watch(int index) {
        if (index >= watchable.size()) {
            return true;
        }
        if (hub.spectate(player, watchable.get(index))) {
            return false;
        }
        fail("match-over");
        return true;
    }

    private void table(GameDefinition definition) {
        if (hub.lobby().hosting(player.getUniqueId()).isPresent()) {
            hub.lobby().cancel(player.getUniqueId());
            say("lobby.table-closed");
            return;
        }
        long stake = stake();
        Refusal refusal = hub.lobby().open(definition, player, stake);
        if (refusal != null) {
            fail(refusal, "");
            return;
        }
        Sounds.play(player, "BLOCK_NOTE_BLOCK_CHIME", 1.2F);
        say("lobby.table-open", "{game}", definition.name());
        hub.announce(player, definition, stake);
    }

    private void challenge(GameDefinition definition, int index) {
        if (index >= nearby.size()) {
            return;
        }
        Player target = nearby.get(index);
        Refusal refusal = target.isOnline() ? hub.lobby().invite(definition, player, target, stake())
                : Refusal.of("not-online");
        if (refusal != null) {
            fail(refusal, target.getName());
            return;
        }
        GameCommand.sendInvite(hub, definition, player, target, stake());
        say("menu-screen.challenged", "{player}", target.getName());
    }

    private long stake() {
        return chips.get(Math.min(chip, chips.size() - 1));
    }

    void close() {
        if (closed) {
            return;
        }
        closed = true;
        poll.cancel();
        screen.remove();
    }

    private static List<GameDefinition> games() {
        return new ArrayList<>(GameRegistry.all());
    }

    private String word(String key, String... values) {
        return hub.text().get("menu-screen." + key, values);
    }

    private ItemStack headOf(UUID who) {
        return heads.computeIfAbsent(who, PlayerHeads::of);
    }

    private static String nameOf(String gameId) {
        return GameRegistry.get(gameId).map(GameDefinition::name).orElse(gameId);
    }

    private String shown(long stake) {
        return stake > 0 ? hub.stakes().format(stake) : hub.text().get("free");
    }

    private int[] seats(GameDefinition definition) {
        return seatCounts.computeIfAbsent(definition.id(), id -> {
            GameRules<?> sample = definition.rules().get();
            return new int[]{sample.minSeats(), sample.maxSeats()};
        });
    }

    private String seatText(GameDefinition definition) {
        int[] seats = seats(definition);
        return word("players", "{count}", seats[0] == seats[1] ? String.valueOf(seats[0]) : seats[0] + "-" + seats[1]);
    }

    private void draw() {
        if (closed) {
            return;
        }
        GameDefinition definition = tab == MenuView.Tab.GAMES ? GameRegistry.get(game).orElse(null) : null;
        List<OpenTable> tables = hub.lobby().tables(null).stream().filter(table -> allowed(table.gameId())).toList();
        List<MatchRunner> live = hub.runners().stream().filter(runner -> !runner.match().finished()).toList();
        List<Invites.Invite> invites = hub.lobby().invitesFor(player);
        invite = invites.isEmpty() ? null : invites.get(0);
        List<MenuView.Nav> tabs = List.of(new MenuView.Nav(word("tab-games"), 0),
                new MenuView.Nav(word("tab-tables"), tables.size() + live.size()), new MenuView.Nav(word("tab-record"), 0));
        MenuView.Head head = new MenuView.Head(tabs, tab, notice, invite == null ? null : new MenuView.Invite(headOf(invite.from()),
                word("invite", "{player}", invite.fromName(), "{game}", nameOf(invite.gameId()), "{stake}", shown(invite.stake()))), hover);
        GameDefinition shown = GameRegistry.get(featured).or(() -> GameRegistry.all().stream().findFirst()).orElse(null);
        if (shown == null) {
            hub.closeMenu(player.getUniqueId());
            return;
        }
        MenuView.Stage stage = stage(shown);
        Chrome.Frame frame = switch (tab) {
            case GAMES -> definition == null ? MenuView.games(hub.text(), head, stage, tiles(tables, live))
                    : MenuView.game(hub.text(), head, stage, game(definition, tables, live));
            case TABLES -> MenuView.list(hub.text(), head, stage, rows(tables, live, MenuView.LIST_ROWS));
            case RECORD -> MenuView.record(hub.text(), head, stage, ratings(), record(shown));
        };
        screen.hotspots(frame.hotspots());
        screen.render(frame.sprites());
    }

    private StatsSource.Line line(GameDefinition definition) {
        return Tabletop.statsSource().map(source -> source.line(player.getUniqueId(), definition.id()))
                .filter(line -> line.played() > 0).orElse(null);
    }

    private MenuView.Stage stage(GameDefinition definition) {
        StatsSource.Line line = line(definition);
        String facts = seatText(definition);
        if (line != null) {
            facts += " · " + word("facts", "{rating}", String.valueOf(line.rating()), "{wins}", String.valueOf(line.wins()),
                    "{losses}", String.valueOf(line.losses()));
        }
        return new MenuView.Stage(definition.name(), Palette.of(definition.id()),
                LegacyColors.strip(String.join(" ", definition.description())), facts, hub.sample(definition));
    }

    private boolean allowed(String gameId) {
        return GameRegistry.get(gameId).filter(definition -> player.hasPermission(definition.permission())).isPresent();
    }

    private List<MenuView.Tile> tiles(List<OpenTable> tables, List<MatchRunner> live) {
        List<MenuView.Tile> tiles = new ArrayList<>();
        for (GameDefinition definition : games()) {
            long open = tables.stream().filter(table -> table.gameId().equals(definition.id())).count();
            long playing = live.stream().filter(runner -> runner.definition().id().equals(definition.id())).count();
            boolean allowed = player.hasPermission(definition.permission());
            String badge = allowed ? badge(definition, open, playing) : word("locked");
            tiles.add(new MenuView.Tile(definition.name(), badge, allowed));
        }
        return tiles;
    }

    private String badge(GameDefinition definition, long open, long playing) {
        if (open > 0) {
            return word("open-count", "{count}", String.valueOf(open));
        }
        return playing > 0 ? word("live-count", "{count}", String.valueOf(playing)) : "";
    }

    private int from(int section, int entries, int size) {
        pages[section] %= pageCount(entries, size);
        return pages[section] * size;
    }

    static int pageCount(int entries, int size) {
        return Math.max(1, (entries + size - 1) / size);
    }

    private MenuView.Rows rows(List<OpenTable> tables, List<MatchRunner> live, int size) {
        tableIds.clear();
        watchable.clear();
        List<MenuView.Row> rows = new ArrayList<>();
        int all = tables.size() + live.size();
        int from = from(0, all, size);
        for (int i = from; i < Math.min(from + size, all); i++) {
            rows.add(i < tables.size() ? row(tables.get(i)) : row(live.get(i - tables.size())));
        }
        return new MenuView.Rows(rows, pages[0], pageCount(all, size));
    }

    private MenuView.Row row(OpenTable table) {
        boolean mine = table.host().equals(player.getUniqueId());
        boolean sitting = !mine && table.seated(player.getUniqueId());
        int id = MenuView.JOIN + tableIds.size();
        tableIds.add(table.id());
        String detail = nameOf(table.gameId()) + (table.capacity() > 2 ? " " + table.seats().size() + "/" + table.capacity() : "");
        return new MenuView.Row(id, headOf(table.host()), table.hostName(), detail, shown(table.stake()),
                word(mine ? "yours" : sitting ? "stand" : "join"), !mine);
    }

    private MenuView.Row row(MatchRunner runner) {
        List<Participant> seats = runner.match().seats();
        int id = MenuView.WATCH + watchable.size();
        watchable.add(runner);
        String names = seats.size() == 2 ? seats.get(0).name() + " vs " + seats.get(1).name()
                : seats.get(0).name() + ", " + seats.get(1).name() + " +" + (seats.size() - 2);
        return new MenuView.Row(id, null, names, runner.definition().name(), shown(runner.match().stakeEach() > 0 ? runner.match().pot() : 0),
                word("watch"), player.hasPermission("glaciertabletop.members.tables.spectate"));
    }

    private MenuView.Game game(GameDefinition definition, List<OpenTable> tables, List<MatchRunner> live) {
        String id = definition.id();
        chips = chipValues();
        chip = Math.min(chip, chips.size() - 1);
        List<OpenTable> open = tables.stream().filter(table -> table.gameId().equals(id)).toList();
        List<MatchRunner> playing = live.stream().filter(runner -> runner.definition().id().equals(id)).toList();
        return new MenuView.Game(chips.stream().map(this::shown).toList(), chip, host(), rules ? definition.rulesText() : List.of(),
                rows(open, playing, MenuView.GAME_ROWS), near(definition));
    }

    private MenuView.Host host() {
        OpenTable table = hub.lobby().hosting(player.getUniqueId()).orElse(null);
        if (table == null) {
            return null;
        }
        String name = nameOf(table.gameId());
        String line = word("waiting", "{game}", name, "{stake}", shown(table.stake()));
        String start = table.capacity() <= 2 ? "" : word("start", "{count}", String.valueOf(table.seats().size()),
                "{max}", String.valueOf(table.capacity()));
        return new MenuView.Host(line, table.seats().stream().map(this::headOf).toList(), table.capacity(), start, table.ready());
    }

    private MenuView.Near near(GameDefinition definition) {
        Location here = player.getLocation();
        List<Player> around = new ArrayList<>();
        for (Player other : player.getWorld().getPlayers()) {
            if (other != player && player.canSee(other) && !hub.busy(other.getUniqueId()) && other.hasPermission(definition.permission())
                    && other.getLocation().distanceSquared(here) <= CHALLENGE_RANGE * CHALLENGE_RANGE) {
                around.add(other);
            }
        }
        around.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        nearby.clear();
        int from = from(1, around.size(), MenuView.NEARBY);
        nearby.addAll(around.subList(from, Math.min(from + MenuView.NEARBY, around.size())));
        return new MenuView.Near(nearby.stream().map(Player::getName).toList(), nearby.stream().map(other -> headOf(other.getUniqueId())).toList(),
                pages[1], pageCount(around.size(), MenuView.NEARBY));
    }

    private List<MenuView.Tile> ratings() {
        List<MenuView.Tile> tiles = new ArrayList<>();
        for (GameDefinition definition : games()) {
            StatsSource.Line line = line(definition);
            tiles.add(new MenuView.Tile(definition.name(), line == null ? "" : String.valueOf(line.rating()), true));
        }
        return tiles;
    }

    private MenuView.Record record(GameDefinition definition) {
        StatsSource.Line line = line(definition);
        List<String> values = line == null ? Collections.nCopies(6, "–") : List.of(String.valueOf(line.wins()), String.valueOf(line.losses()),
                String.valueOf(line.draws()), String.valueOf(line.rating()), Math.round(100f * line.wins() / line.played()) + "%",
                String.valueOf(line.best()));
        List<MenuView.Best> best = Tabletop.statsSource().map(source -> source.top(definition.id(), MenuView.TOP_ROWS)).orElse(List.of())
                .stream().map(ranked -> new MenuView.Best(ranked.name(), String.valueOf(ranked.rating()))).toList();
        return new MenuView.Record(values, best);
    }

    private List<Long> chipValues() {
        StakeService stakes = hub.stakes();
        if (!stakes.enabled()) {
            return List.of(0L);
        }
        long max = stakes.max(player);
        Set<Long> values = new LinkedHashSet<>();
        values.add(0L);
        for (long step : CHIP_STEPS) {
            long value = nice(stakes.min() * step);
            if (value <= max) {
                values.add(value);
            }
        }
        return new ArrayList<>(values);
    }

    static long nice(long value) {
        if (value < 10) {
            return value;
        }
        long scale = (long) Math.pow(10, Math.floor(Math.log10(value)));
        long rounded = Math.round((double) value / scale * 2) * scale / 2;
        return Math.max(value, rounded);
    }
}
