package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.api.event.GlacierTabletopMatchEndEvent;
import dev.glacierlabs.glaciertabletop.api.event.GlacierTabletopMatchStartEvent;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.platform.ScheduledTask;
import dev.glacierlabs.glaciertabletop.runtime.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class MatchRunner implements MatchHost {
    private static final long CLICK_GAP_MILLIS = 150;
    private static final long ARM_MILLIS = 3000;
    private static final long NOTICE_MILLIS = 2500;
    private static final long END_SCREEN_TICKS = 15 * 20L;
    private static final long HOVER_PERIOD_TICKS = 2;
    private static final int WARN_SECONDS = 5;
    private static final long PARTY_MILLIS = 2600;
    private static final long REMATCH_TICKS = 3;

    private final Tabletop hub;
    private final String id;
    private final GameDefinition definition;
    private final BoardView view;
    private final Match match;
    private final List<ItemStack> heads = new ArrayList<>();
    private final Map<UUID, Viewer> viewers = new ConcurrentHashMap<>();
    private final Set<UUID> rematch = ConcurrentHashMap.newKeySet();
    private final Map<UUID, List<String>> gains = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final StakeService stakes;
    private volatile boolean stopping;
    private volatile boolean seatGone;
    private volatile long partyUntil;
    private volatile ScheduledTask ticker = ScheduledTask.NONE;
    private volatile ScheduledTask closer = ScheduledTask.NONE;

    private static final class Viewer {
        final Player player;
        final int seat;
        volatile Screen screen;
        volatile Seat chair;
        volatile ScheduledTask hoverTask = ScheduledTask.NONE;
        volatile int hover = ViewContext.NO_HOVER;
        volatile boolean rules;
        volatile long resignArmedUntil;
        volatile long leaveArmedUntil;
        volatile String notice;
        volatile long noticeUntil;
        volatile long lastClick;
        volatile Location origin;
        volatile boolean party;

        Viewer(Player player, int seat) {
            this.player = player;
            this.seat = seat;
        }

        boolean expire(long now) {
            boolean resign = resignArmedUntil != 0 && now > resignArmedUntil;
            boolean leave = leaveArmedUntil != 0 && now > leaveArmedUntil;
            boolean said = noticeUntil != 0 && now > noticeUntil;
            if (resign) {
                resignArmedUntil = 0;
            }
            if (leave) {
                leaveArmedUntil = 0;
            }
            if (said) {
                noticeUntil = 0;
                notice = null;
            }
            return resign || leave || said;
        }
    }

    MatchRunner(Tabletop hub, String id, GameDefinition definition, List<Player> players, long stakeEach,
                StakeService stakes) {
        this.hub = hub;
        this.id = id;
        this.definition = definition;
        this.stakes = stakes;
        this.view = definition.view().get();
        List<Participant> seats = new ArrayList<>();
        for (int seat = 0; seat < players.size(); seat++) {
            Player player = players.get(seat);
            seats.add(new Participant(player.getUniqueId(), player.getName()));
            heads.add(PlayerHeads.of(player.getUniqueId()));
            viewers.put(player.getUniqueId(), new Viewer(player, seat));
        }
        this.match = new Match(id, definition.id(), definition.rules().get(), seats, stakeEach,
                definition.settings(), this, new SecureRandom());
    }

    public String id() {
        return id;
    }

    public GameDefinition definition() {
        return definition;
    }

    public Match match() {
        return match;
    }

    void begin() {
        for (Viewer viewer : viewers.values()) {
            Platform.runFor(viewer.player, () -> open(viewer, true));
        }
        ticker = Platform.scheduler().runGlobalTimer(this::second, 20L, 20L);
        Platform.runGlobal(() -> Bukkit.getPluginManager().callEvent(new GlacierTabletopMatchStartEvent(definition.id(),
                match.seats().stream().map(Participant::id).toList(), match.stakeEach())));
    }

    void watch(Player player) {
        match.addSpectator(player.getUniqueId());
        Viewer viewer = new Viewer(player, -1);
        viewers.put(player.getUniqueId(), viewer);
        Platform.runFor(player, () -> open(viewer, false));
    }

    private void open(Viewer viewer, boolean sit) {
        if (closed.get() || !viewer.player.isOnline() || viewers.get(viewer.player.getUniqueId()) != viewer) {
            return;
        }
        viewer.lastClick = System.currentTimeMillis();
        viewer.origin = viewer.player.getLocation();
        Screen.face(viewer.player);
        ScreenGeometry.Plane plane = Screen.planeFor(viewer.player);
        if (sit) {
            viewer.chair = Seat.sit(viewer.player);
        }
        viewer.screen = new Screen(hub.plugin(), viewer.player, plane);
        viewer.hoverTask = Platform.scheduler().runForTimer(viewer.player, () -> poll(viewer), 4L, HOVER_PERIOD_TICKS);
        Sounds.play(viewer.player, "BLOCK_AMETHYST_BLOCK_CHIME", 1.2F);
        draw(viewer);
    }

    private void poll(Viewer viewer) {
        Screen screen = viewer.screen;
        if (screen == null) {
            return;
        }
        if (viewer.seat < 0 && Screen.left(viewer.player, viewer.origin)) {
            leave(viewer.player);
            return;
        }
        int hover = screen.look().orElse(ViewContext.NO_HOVER);
        long now = System.currentTimeMillis();
        boolean expired = viewer.expire(now) || viewer.party && now > partyUntil;
        if (hover != viewer.hover || expired) {
            if (hover != viewer.hover && hover != ViewContext.NO_HOVER) {
                Sounds.play(viewer.player, "BLOCK_NOTE_BLOCK_HAT", 1.8F);
            }
            viewer.hover = hover;
            draw(viewer);
        }
    }

    private void draw(Viewer viewer) {
        Screen screen = viewer.screen;
        if (screen == null || closed.get()) {
            return;
        }
        long now = System.currentTimeMillis();
        UUID uuid = viewer.player.getUniqueId();
        viewer.party = match.finished() && now < partyUntil;
        Composer.Rematch again = seatGone ? Composer.Rematch.GONE
                : rematch.contains(uuid) ? Composer.Rematch.WAITING : Composer.Rematch.OPEN;
        Composer.Overlay overlay = new Composer.Overlay(viewer.rules, now < viewer.resignArmedUntil,
                definition.rulesText(), again, viewer.party, gains.getOrDefault(uuid, List.of()));
        String notice = now < viewer.noticeUntil ? viewer.notice : null;
        if (notice == null && now < viewer.leaveArmedUntil) {
            notice = hub.text().get("leave-confirm");
        }
        String stake = match.stakeEach() > 0 ? stakes.format(match.pot()) : "";
        Chrome.Frame frame = Composer.compose(new ViewContext(match, viewer.seat, viewer.hover), view,
                new Composer.Heading(definition.name(), stake, heads), hub.text(), overlay, notice);
        screen.hotspots(frame.hotspots());
        screen.render(frame.sprites());
    }

    private void second() {
        if (closed.get()) {
            return;
        }
        match.tick();
        if (match.finished()) {
            return;
        }
        for (Viewer viewer : viewers.values()) {
            if (viewer.seat >= 0 && match.acting(viewer.seat) && match.secondsLeft(viewer.seat) <= WARN_SECONDS) {
                Sounds.play(viewer.player, "BLOCK_NOTE_BLOCK_HAT", 0.7F);
            }
        }
    }

    public boolean owns(Entity entity) {
        for (Viewer viewer : viewers.values()) {
            Screen screen = viewer.screen;
            Seat chair = viewer.chair;
            if (screen != null && screen.owns(entity) || chair != null && chair.holds(entity)) {
                return true;
            }
        }
        return false;
    }

    public boolean watching(Player player) {
        Viewer viewer = viewers.get(player.getUniqueId());
        return viewer != null && viewer.seat < 0;
    }

    public void click(Player player) {
        Viewer viewer = viewers.get(player.getUniqueId());
        if (viewer == null || viewer.screen == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - viewer.lastClick < CLICK_GAP_MILLIS) {
            return;
        }
        viewer.lastClick = now;
        OptionalInt look = viewer.screen.look();
        if (look.isEmpty()) {
            return;
        }
        int target = look.getAsInt();
        UUID uuid = player.getUniqueId();
        switch (target) {
            case Hotspot.RULES -> {
                viewer.rules = !viewer.rules;
                Sounds.play(player, "ITEM_BOOK_PAGE_TURN");
                draw(viewer);
            }
            case Hotspot.DRAW -> {
                if (match.offerDraw(uuid) && !match.finished()) {
                    notifyOthers(uuid, hub.text().get("draw-offered", "{name}", player.getName()));
                }
            }
            case Hotspot.RESIGN -> resign(viewer, now);
            case Hotspot.REMATCH -> rematch(viewer);
            case Hotspot.LEAVE -> leave(player);
            default -> {
                if (target <= Hotspot.CHOICE) {
                    match.choose(uuid, Hotspot.CHOICE - target);
                } else if (target >= 0 && viewer.seat >= 0) {
                    move(viewer, target);
                }
            }
        }
    }

    private void resign(Viewer viewer, long now) {
        if (now < viewer.resignArmedUntil) {
            viewer.resignArmedUntil = 0;
            match.resign(viewer.player.getUniqueId());
            return;
        }
        viewer.resignArmedUntil = now + ARM_MILLIS;
        Sounds.play(viewer.player, "BLOCK_NOTE_BLOCK_BASS", 0.8F);
        draw(viewer);
    }

    private void move(Viewer viewer, int target) {
        if (match.acting(viewer.seat)) {
            int cell = view.target(new ViewContext(match, viewer.seat, viewer.hover), target);
            match.click(viewer.player.getUniqueId(), cell);
            return;
        }
        notice(viewer, hub.text().get("not-your-turn"));
        Sounds.play(viewer.player, "BLOCK_NOTE_BLOCK_BASS", 0.6F);
    }

    private void notice(Viewer viewer, String text) {
        viewer.notice = text;
        viewer.noticeUntil = System.currentTimeMillis() + NOTICE_MILLIS;
        draw(viewer);
    }

    private void notifyOthers(UUID from, String text) {
        for (Viewer viewer : viewers.values()) {
            if (!viewer.player.getUniqueId().equals(from)) {
                Platform.runFor(viewer.player, () -> notice(viewer, text));
            }
        }
    }

    private void rematch(Viewer viewer) {
        if (!match.finished() || match.voided() || viewer.seat < 0 || seatGone) {
            return;
        }
        if (!rematch.add(viewer.player.getUniqueId())) {
            return;
        }
        List<Player> players = new ArrayList<>();
        for (Participant participant : match.seats()) {
            Player player = Bukkit.getPlayer(participant.id());
            if (player == null || !viewers.containsKey(participant.id())) {
                notice(viewer, hub.text().get("rematch-gone"));
                return;
            }
            players.add(player);
        }
        if (rematch.size() < match.seats().size()) {
            notifyOthers(viewer.player.getUniqueId(), hub.text().get("rematch-asked", "{name}", viewer.player.getName()));
            draw(viewer);
            return;
        }
        Collections.rotate(players, -1);
        Platform.runGlobal(() -> {
            if (closed.get()) {
                return;
            }
            shutdown();
            Platform.scheduler().runGlobalLater(() -> again(players), REMATCH_TICKS);
        });
    }

    private void again(List<Player> players) {
        boolean gone = GameRegistry.get(definition.id()).isEmpty() || Tabletop.get().orElse(null) != hub;
        Refusal refusal = gone ? Refusal.of("table-gone") : hub.start(definition, players, match.stakeEach());
        if (refusal == null) {
            return;
        }
        for (Player player : players) {
            player.sendMessage(hub.text().get("rematch-failed"));
            GameCommand.refuse(player, hub, refusal, "");
        }
    }

    public void sneak(Player player) {
        Viewer viewer = viewers.get(player.getUniqueId());
        if (viewer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (match.finished() || viewer.seat < 0 || now < viewer.leaveArmedUntil) {
            viewer.leaveArmedUntil = 0;
            leave(player);
            return;
        }
        viewer.leaveArmedUntil = now + ARM_MILLIS;
        Sounds.play(player, "BLOCK_NOTE_BLOCK_BASS", 0.8F);
        draw(viewer);
    }

    public void leave(Player player) {
        UUID uuid = player.getUniqueId();
        Viewer viewer = viewers.remove(uuid);
        if (viewer == null) {
            return;
        }
        boolean ended = match.finished();
        rematch.remove(uuid);
        match.quit(uuid);
        hub.released(uuid, this);
        Platform.runFor(player, () -> teardown(viewer));
        if (viewer.seat >= 0) {
            seatGone = true;
            if (ended && !match.voided()) {
                notifyOthers(uuid, hub.text().get("rematch-gone"));
            }
        }
        boolean seatsLeft = viewers.values().stream().anyMatch(other -> other.seat >= 0);
        if (!seatsLeft) {
            shutdown();
        }
    }

    private void teardown(Viewer viewer) {
        viewer.hoverTask.cancel();
        Screen screen = viewer.screen;
        viewer.screen = null;
        if (screen != null) {
            screen.remove();
        }
        Seat chair = viewer.chair;
        viewer.chair = null;
        if (chair != null) {
            chair.stand();
        }
    }

    public void shutdown() {
        if (!match.finished()) {
            stopping = true;
            match.voidMatch();
        }
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        ticker.cancel();
        closer.cancel();
        for (Viewer viewer : viewers.values()) {
            hub.released(viewer.player.getUniqueId(), this);
            if (Platform.ownsEntity(viewer.player)) {
                teardown(viewer);
            } else {
                Platform.runFor(viewer.player, () -> teardown(viewer), () -> teardown(viewer));
            }
        }
        viewers.clear();
        hub.closed(this);
    }

    @Override
    public void render() {
        for (Viewer viewer : viewers.values()) {
            Platform.runFor(viewer.player, () -> draw(viewer));
        }
    }

    @Override
    public void sound(UUID player, Cue cue) {
        switch (cue) {
            case SELECT -> play(player, "UI_BUTTON_CLICK", 1.6F);
            case OFFER -> everyone("BLOCK_NOTE_BLOCK_CHIME", 1.2F);
            case MOVE -> everyone("BLOCK_AMETHYST_BLOCK_HIT", 1.4F);
        }
    }

    private void play(UUID player, String sound, float pitch) {
        Viewer viewer = viewers.get(player);
        if (viewer != null) {
            Sounds.play(viewer.player, sound, pitch);
        }
    }

    private void everyone(String sound, float pitch) {
        for (Viewer viewer : viewers.values()) {
            Sounds.play(viewer.player, sound, pitch);
        }
    }

    @Override
    public void finished(MatchResultData result) {
        ticker.cancel();
        partyUntil = now() + PARTY_MILLIS;
        if (stopping) {
            conclude(result, settle(result));
        } else {
            Platform.runGlobal(() -> conclude(result, settle(result)));
        }
        if (!result.voided()) {
            fanfare(result.outcome());
        }
        if (!closed.get() && !stopping) {
            render();
            closer = Platform.scheduler().runGlobalLater(this::shutdown, END_SCREEN_TICKS);
        }
    }

    private void fanfare(Outcome outcome) {
        for (Viewer viewer : viewers.values()) {
            if (outcome.kind() == Outcome.Kind.DRAW || viewer.seat < 0) {
                Sounds.play(viewer.player, "BLOCK_NOTE_BLOCK_CHIME");
            } else if (outcome.winner() == viewer.seat) {
                Sounds.play(viewer.player, "UI_TOAST_CHALLENGE_COMPLETE");
            } else {
                Sounds.play(viewer.player, "BLOCK_BEACON_DEACTIVATE");
            }
        }
    }

    private StakeService.Payout settle(MatchResultData result) {
        if (result.stakeEach() <= 0) {
            return StakeService.Payout.NONE;
        }
        try {
            return stakes.settle(result);
        } catch (RuntimeException failed) {
            hub.plugin().getLogger().log(Level.SEVERE, "Could not pay out match " + result.matchId() + ".", failed);
            return StakeService.Payout.NONE;
        }
    }

    private void conclude(MatchResultData result, StakeService.Payout payout) {
        Map<UUID, Integer> before = ratings();
        Bukkit.getPluginManager().callEvent(new GlacierTabletopMatchEndEvent(result.gameId(), result.seats(),
                result.voided() ? null : result.winner(), result.reason(), result.pot(), result.voided()));
        Map<UUID, Integer> after = ratings();
        for (UUID seat : result.seats()) {
            List<String> lines = new ArrayList<>();
            String money = moneyLine(seat, payout);
            if (money != null) {
                lines.add(money);
            }
            Integer rating = after.get(seat);
            if (rating != null && !result.voided()) {
                lines.add(ratingLine(rating, rating - before.getOrDefault(seat, rating)));
            }
            gains.put(seat, lines);
        }
        if (!closed.get() && !stopping) {
            render();
        }
    }

    private String moneyLine(UUID seat, StakeService.Payout payout) {
        if (seat.equals(payout.winner()) && payout.prize() > 0) {
            return Theme.bold(Theme.GOLD, "+" + stakes.format(payout.prize()));
        }
        if (payout.returned().contains(seat)) {
            return hub.text().get("stake-returned", "{stake}", stakes.format(payout.each()));
        }
        return payout.winner() != null && payout.each() > 0
                ? "-" + stakes.format(payout.each()) : null;
    }

    private String ratingLine(int rating, int change) {
        String signed = change == 0 ? "±0" : change > 0 ? "+" + change : String.valueOf(change);
        return hub.text().get("rating", "{rating}", String.valueOf(rating)) + " " + signed;
    }

    private Map<UUID, Integer> ratings() {
        Map<UUID, Integer> ratings = new HashMap<>();
        Tabletop.statsSource().ifPresent(source -> {
            for (Participant seat : match.seats()) {
                ratings.put(seat.id(), source.rating(seat.id(), definition.id()));
            }
        });
        return ratings;
    }

    @Override
    public long now() {
        return System.currentTimeMillis();
    }
}
