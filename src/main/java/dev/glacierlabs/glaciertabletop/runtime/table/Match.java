package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

public final class Match {
    private static final long CLICK_WINDOW_MILLIS = 200;
    private static final int STRIKES_TO_LOSE = 2;

    private final String id;
    private final String gameId;
    private final GameRules<GameState> rules;
    private final List<Participant> seats;
    private final long stakeEach;
    private final MatchSettings settings;
    private final MatchHost host;
    private final Random random;
    private final Set<UUID> spectators = ConcurrentHashMap.newKeySet();
    private final int[] selected;
    private final List<List<Move>> choices = new ArrayList<>();
    private final int[] strikes;
    private final int[] secondsLeft;
    private final int[] totalLeft;
    private final int[] turnLength;
    private final boolean[] acting;
    private final Set<Integer> gone = new HashSet<>();
    private final Map<Integer, List<Move>> legal = new HashMap<>();
    private UUID lastClicker;
    private int lastClickCell = Integer.MIN_VALUE;
    private long lastClickAt;
    private GameState state;
    private GameState previous;
    private Move lastMove;
    private int lastMover = -1;
    private int drawOffer = -1;
    private final Set<Integer> agreed = new HashSet<>();
    private Outcome finalOutcome;
    private boolean voided;

    public Match(String id, String gameId, GameRules<?> rules, List<Participant> seats, long stakeEach,
                 MatchSettings settings, MatchHost host, Random random) {
        this(id, gameId, rules, seats, stakeEach, settings, host, random, null);
    }

    @SuppressWarnings("unchecked")
    public Match(String id, String gameId, GameRules<?> rules, List<Participant> seats, long stakeEach,
                 MatchSettings settings, MatchHost host, Random random, GameState initial) {
        this.id = id;
        this.gameId = gameId;
        this.rules = (GameRules<GameState>) rules;
        this.seats = List.copyOf(seats);
        this.stakeEach = stakeEach;
        this.settings = settings;
        this.host = host;
        this.random = random;
        int count = seats.size();
        this.selected = new int[count];
        Arrays.fill(selected, -1);
        for (int seat = 0; seat < count; seat++) {
            choices.add(List.of());
        }
        this.strikes = new int[count];
        this.secondsLeft = new int[count];
        Arrays.fill(secondsLeft, settings.turnSeconds());
        this.turnLength = secondsLeft.clone();
        this.totalLeft = new int[count];
        Arrays.fill(totalLeft, settings.totalSeconds());
        this.acting = new boolean[count];
        this.state = initial != null ? initial : this.rules.start(count, random);
        refreshActing(-1, -1, true);
    }

    public String id() {
        return id;
    }

    public String gameId() {
        return gameId;
    }

    public GameRules<GameState> rules() {
        return rules;
    }

    public List<Participant> seats() {
        return seats;
    }

    public long stakeEach() {
        return stakeEach;
    }

    public long pot() {
        return stakeEach * seats.size();
    }

    public MatchSettings settings() {
        return settings;
    }

    public synchronized GameState state() {
        return state;
    }

    public synchronized GameState previous() {
        return previous;
    }

    public synchronized Move lastMove() {
        return lastMove;
    }

    public synchronized int lastMover() {
        return lastMover;
    }

    public int seatOf(UUID player) {
        for (int seat = 0; seat < seats.size(); seat++) {
            if (seats.get(seat).id().equals(player)) {
                return seat;
            }
        }
        return -1;
    }

    public Set<UUID> spectators() {
        return Collections.unmodifiableSet(spectators);
    }

    public synchronized void addSpectator(UUID player) {
        if (seatOf(player) < 0) {
            spectators.add(player);
        }
    }

    public synchronized boolean finished() {
        return finalOutcome != null;
    }

    public synchronized Outcome outcome() {
        return finalOutcome != null ? finalOutcome : state.outcome();
    }

    public synchronized boolean voided() {
        return voided;
    }

    public synchronized int selected(int seat) {
        return selected[seat];
    }

    public synchronized List<Move> choices(int seat) {
        return choices.get(seat);
    }

    synchronized boolean timedOut(int seat) {
        return strikes[seat] > 0;
    }

    public synchronized int secondsLeft(int seat) {
        return secondsLeft[seat];
    }

    public synchronized int turnLength(int seat) {
        return turnLength[seat];
    }

    public synchronized int totalLeft(int seat) {
        return totalLeft[seat];
    }

    public synchronized boolean acting(int seat) {
        return acting[seat];
    }

    public synchronized int drawOfferedBy() {
        return drawOffer;
    }

    public synchronized boolean agreedToDraw(int seat) {
        return agreed.contains(seat);
    }

    private void forgetDraw() {
        drawOffer = -1;
        agreed.clear();
    }

    public synchronized List<Move> legal(int seat) {
        return finished() ? List.of() : moves(seat);
    }

    private List<Move> moves(int seat) {
        return legal.computeIfAbsent(seat, at -> List.copyOf(rules.legalMoves(state, at)));
    }

    private void moveTo(GameState next) {
        previous = state;
        state = next;
        legal.clear();
    }

    public synchronized Set<Integer> hints(int seat) {
        Set<Integer> targets = new LinkedHashSet<>();
        int from = selected[seat];
        for (Move move : legal(seat)) {
            if (from >= 0 ? move.from() == from : move.from() < 0) {
                targets.add(move.to());
            }
        }
        return targets;
    }

    public synchronized Set<Integer> sources(int seat) {
        Set<Integer> from = new LinkedHashSet<>();
        for (Move move : legal(seat)) {
            if (move.from() >= 0) {
                from.add(move.from());
            }
        }
        return from;
    }

    public synchronized boolean click(UUID player, int cell) {
        int seat = seatOf(player);
        if (seat < 0 || finished() || gone.contains(seat)) {
            return false;
        }
        long now = host.now();
        if (player.equals(lastClicker) && cell == lastClickCell && now - lastClickAt < CLICK_WINDOW_MILLIS) {
            return false;
        }
        lastClicker = player;
        lastClickCell = cell;
        lastClickAt = now;
        List<Move> moves = moves(seat);
        if (moves.isEmpty()) {
            return false;
        }
        choices.set(seat, List.of());
        List<Move> direct = new ArrayList<>();
        List<Move> fromSelected = new ArrayList<>();
        boolean isSource = false;
        for (Move move : moves) {
            if (move.from() < 0 && move.to() == cell) {
                direct.add(move);
            }
            if (move.from() >= 0 && move.from() == selected[seat] && move.to() == cell) {
                fromSelected.add(move);
            }
            if (move.from() == cell) {
                isSource = true;
            }
        }
        List<Move> candidates = fromSelected.isEmpty() ? direct : fromSelected;
        if (!candidates.isEmpty()) {
            if (candidates.size() > 1 && candidates.stream().allMatch(rules::asksChoice)) {
                choices.set(seat, List.copyOf(candidates));
                host.render();
                return true;
            }
            play(seat, candidates.get(0), true);
            return true;
        }
        if (isSource && selected[seat] != cell) {
            selected[seat] = cell;
            host.sound(player, MatchHost.Cue.SELECT);
        } else {
            selected[seat] = -1;
        }
        host.render();
        return true;
    }

    public synchronized boolean choose(UUID player, int index) {
        int seat = seatOf(player);
        if (seat < 0 || finished() || index < 0 || index >= choices.get(seat).size()) {
            return false;
        }
        play(seat, choices.get(seat).get(index), true);
        return true;
    }

    private void play(int seat, Move move, boolean byPlayer) {
        moveTo(rules.apply(state, seat, move));
        lastMove = move;
        lastMover = seat;
        Arrays.fill(selected, -1);
        clearChoices();
        if (byPlayer) {
            strikes[seat] = 0;
        }
        forgetDraw();
        refreshActing(previous.turn(), seat, rules.keepsClock(previous, state, move));
        host.sound(seats.get(seat).id(), MatchHost.Cue.MOVE);
        if (state.finished()) {
            finish(state.outcome(), false);
            return;
        }
        host.render();
    }

    private void refreshActing(int turnBefore, int mover, boolean keepClock) {
        for (int seat = 0; seat < seats.size(); seat++) {
            boolean now = !gone.contains(seat) && !moves(seat).isEmpty();
            boolean fresh = !acting[seat] || seat == mover && !keepClock || state.turn() == seat && turnBefore != seat;
            if (now && fresh) {
                wind(seat);
            }
            acting[seat] = now;
        }
    }

    private void wind(int seat) {
        turnLength[seat] = Math.max(1, rules.clock(state, seat, settings.turnSeconds()));
        secondsLeft[seat] = turnLength[seat];
    }

    private void clearChoices() {
        for (int seat = 0; seat < choices.size(); seat++) {
            choices.set(seat, List.of());
        }
    }

    public synchronized void tick() {
        if (finished()) {
            return;
        }
        if (everyoneMissedTwice()) {
            finish(Outcome.draw("timeout"), false);
            return;
        }
        boolean[] due = acting.clone();
        for (int seat = 0; seat < seats.size(); seat++) {
            if (!due[seat] || !acting[seat]) {
                continue;
            }
            secondsLeft[seat]--;
            if (settings.totalSeconds() > 0) {
                totalLeft[seat]--;
                if (totalLeft[seat] <= 0) {
                    if (!eliminate(seat, "time")) {
                        return;
                    }
                    continue;
                }
            }
            if (secondsLeft[seat] <= 0) {
                timeout(seat);
                if (finished()) {
                    return;
                }
            }
        }
        host.render();
    }

    private boolean everyoneMissedTwice() {
        if (seats.size() != 2) {
            return false;
        }
        for (int seat = 0; seat < seats.size(); seat++) {
            boolean missing = acting[seat] && secondsLeft[seat] <= 1 && rules.strikes(state, seat)
                    && strikes[seat] + 1 >= STRIKES_TO_LOSE;
            if (!missing) {
                return false;
            }
        }
        return true;
    }

    private void timeout(int seat) {
        if (rules.strikes(state, seat)) {
            strikes[seat]++;
        }
        if (strikes[seat] >= STRIKES_TO_LOSE) {
            eliminate(seat, "timeout");
            return;
        }
        int steps = 0;
        int turn = state.turn();
        while (!finished() && steps++ < rules.autoSteps()) {
            if (moves(seat).isEmpty() || state.turn() != turn) {
                break;
            }
            List<Move> asked = choices.get(seat);
            play(seat, asked.isEmpty() ? rules.autoMove(state, seat, random) : asked.get(0), false);
        }
        wind(seat);
        acting[seat] = !finished() && !moves(seat).isEmpty();
    }

    public synchronized boolean out(int seat) {
        return gone.contains(seat) || rules.out(state, seat);
    }

    private boolean eliminate(int seat, String reason) {
        if (gone.contains(seat)) {
            return true;
        }
        if (seats.size() > 2) {
            GameState after = rules.leave(state, seat);
            if (after != null) {
                gone.add(seat);
                forgetDraw();
                moveTo(after);
                Arrays.fill(selected, -1);
                clearChoices();
                refreshActing(previous.turn(), -1, true);
                acting[seat] = false;
                if (state.finished()) {
                    finish(state.outcome(), false);
                    return false;
                }
                host.render();
                return true;
            }
        }
        finish(Outcome.win(other(seat), reason), false);
        return false;
    }

    private int other(int seat) {
        return seats.size() == 2 ? 1 - seat : -1;
    }

    public synchronized void resign(UUID player) {
        int seat = seatOf(player);
        if (seat >= 0 && !finished()) {
            eliminate(seat, "resign");
        }
    }

    public synchronized boolean offerDraw(UUID player) {
        int seat = seatOf(player);
        if (seat < 0 || finished() || !settings.drawOffers() || out(seat) || !agreed.add(seat)) {
            return false;
        }
        if (IntStream.range(0, seats.size()).allMatch(at -> out(at) || agreed.contains(at))) {
            finish(Outcome.draw("agreed"), false);
            return true;
        }
        if (drawOffer < 0) {
            drawOffer = seat;
        }
        host.sound(player, MatchHost.Cue.OFFER);
        host.render();
        return true;
    }

    public synchronized void quit(UUID player) {
        if (spectators.remove(player)) {
            return;
        }
        int seat = seatOf(player);
        if (seat >= 0 && !finished()) {
            eliminate(seat, "quit");
        }
    }

    public synchronized void voidMatch() {
        finish(Outcome.draw("void"), true);
    }

    private void finish(Outcome outcome, boolean voidIt) {
        if (finished()) {
            return;
        }
        finalOutcome = outcome;
        voided = voidIt;
        List<UUID> ids = seats.stream().map(Participant::id).toList();
        host.finished(new MatchResultData(id, gameId, ids, outcome, stakeEach, pot(), outcome.reason(), voidIt));
    }
}
