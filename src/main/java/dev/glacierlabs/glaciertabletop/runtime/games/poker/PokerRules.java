package dev.glacierlabs.glaciertabletop.runtime.games.poker;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

public final class PokerRules implements GameRules<PokerState> {
    public static final int FOLD = 900;
    public static final int CALL = 901;
    public static final int RAISE_MIN = 902;
    public static final int RAISE_HALF = 903;
    public static final int RAISE_POT = 904;
    public static final int ALL_IN = 905;
    public static final int DEAL = 906;
    public static final String ACT = "act";
    private static final int SHOWDOWN_SECONDS = 12;

    private final int startChips;
    private final int bigBlind;
    private final int blindUpHands;
    private final int maxHands;
    private final int maxSeats;

    public PokerRules() {
        this(1000, 20, 6, 40, 6);
    }

    public PokerRules(int startChips, int bigBlind, int blindUpHands, int maxHands, int maxSeats) {
        this.startChips = Math.max(100, Math.min(1_000_000, startChips));
        this.bigBlind = Math.max(2, Math.min(this.startChips, bigBlind) / 2 * 2);
        this.blindUpHands = Math.max(0, blindUpHands);
        this.maxHands = Math.max(1, maxHands);
        this.maxSeats = Math.max(2, Math.min(6, maxSeats));
    }

    @Override
    public String id() {
        return "poker";
    }

    @Override
    public int maxSeats() {
        return maxSeats;
    }

    @Override
    public int autoSteps() {
        return 1;
    }

    @Override
    public PokerState start(int seats, Random random) {
        PokerState state = new PokerState(seats);
        Arrays.fill(state.chips, startChips);
        state.seed = random.nextLong();
        state.dealer = seats - 1;
        deal(state);
        return state;
    }

    @Override
    public int clock(PokerState state, int seat, int turnSeconds) {
        return state.phase == PokerState.Phase.SHOWDOWN ? Math.min(turnSeconds, SHOWDOWN_SECONDS) : turnSeconds;
    }

    @Override
    public boolean out(PokerState state, int seat) {
        return state.out[seat];
    }

    @Override
    public boolean strikes(PokerState state, int seat) {
        return state.phase == PokerState.Phase.BETTING;
    }

    @Override
    public List<Move> legalMoves(PokerState state, int seat) {
        List<Move> moves = new ArrayList<>();
        if (state.outcome.kind() != Outcome.Kind.RUNNING || seat < 0 || seat >= state.seats || state.out[seat]) {
            return moves;
        }
        if (state.phase == PokerState.Phase.SHOWDOWN) {
            if (!state.acted[seat]) {
                moves.add(new Move(ACT, -1, DEAL, 0));
            }
            return moves;
        }
        if (state.toAct != seat) {
            return moves;
        }
        int toCall = state.toCall(seat);
        int stack = state.chips[seat];
        if (toCall > 0) {
            moves.add(new Move(ACT, -1, FOLD, 0));
        }
        moves.add(new Move(ACT, -1, CALL, state.bet[seat] + Math.min(toCall, stack)));
        if (stack > toCall && rivalsCanAct(state, seat)) {
            int potAfterCall = state.pot() + toCall;
            int[] cells = {RAISE_MIN, RAISE_HALF, RAISE_POT};
            int[] totals = {state.currentBet + state.minRaise, state.currentBet + Math.max(state.minRaise, potAfterCall / 2),
                    state.currentBet + Math.max(state.minRaise, potAfterCall)};
            int previous = -1;
            for (int i = 0; i < 3; i++) {
                int total = totals[i];
                if (total - state.bet[seat] < stack && total != previous) {
                    moves.add(new Move(ACT, -1, cells[i], total));
                    previous = total;
                }
            }
            moves.add(new Move(ACT, -1, ALL_IN, state.bet[seat] + stack));
        }
        return moves;
    }

    @Override
    public PokerState apply(PokerState current, int seat, Move move) {
        if (!legalMoves(current, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        PokerState state = current.copy();
        if (move.to() == DEAL) {
            state.acted[seat] = true;
            dealWhenReady(state);
            return state;
        }
        switch (move.to()) {
            case FOLD -> {
                state.folded[seat] = true;
                state.lastAction[seat] = "fold";
            }
            case CALL -> {
                int pay = move.extra() - state.bet[seat];
                put(state, seat, pay);
                state.lastAction[seat] = pay == 0 ? "check" : state.allIn[seat] ? "all-in" : "call";
            }
            default -> {
                int total = move.extra();
                put(state, seat, total - state.bet[seat]);
                int raise = state.bet[seat] - state.currentBet;
                if (raise > 0) {
                    state.minRaise = Math.max(state.minRaise, raise);
                    state.currentBet = state.bet[seat];
                    for (int s = 0; s < state.seats; s++) {
                        if (s != seat) {
                            state.acted[s] = false;
                        }
                    }
                }
                state.lastAction[seat] = state.allIn[seat] ? "all-in" : "raise";
            }
        }
        state.acted[seat] = true;
        advance(state);
        return state;
    }

    @Override
    public PokerState leave(PokerState current, int seat) {
        PokerState state = current.copy();
        if (state.out[seat]) {
            return state;
        }
        state.folded[seat] = true;
        state.out[seat] = true;
        state.chips[seat] = 0;
        state.lastAction[seat] = "left";
        if (live(state) <= 1) {
            finish(state, "chips");
            return state;
        }
        if (state.phase == PokerState.Phase.SHOWDOWN) {
            dealWhenReady(state);
        } else if (state.toAct == seat || contenders(state).size() == 1) {
            advance(state);
        }
        return state;
    }

    @Override
    public Move autoMove(PokerState state, int seat, Random random) {
        if (state.phase == PokerState.Phase.SHOWDOWN) {
            return new Move(ACT, -1, DEAL, 0);
        }
        int toCall = state.toCall(seat);
        return toCall == 0 ? new Move(ACT, -1, CALL, state.bet[seat]) : new Move(ACT, -1, FOLD, 0);
    }

    private static void put(PokerState state, int seat, int amount) {
        int pay = Math.min(amount, state.chips[seat]);
        state.chips[seat] -= pay;
        state.bet[seat] += pay;
        state.committed[seat] += pay;
        if (state.chips[seat] == 0) {
            state.allIn[seat] = true;
        }
    }

    private static int live(PokerState state) {
        int count = 0;
        for (int s = 0; s < state.seats; s++) {
            if (!state.out[s]) {
                count++;
            }
        }
        return count;
    }

    private static int next(PokerState state, int from, boolean needsAction) {
        for (int step = 1; step <= state.seats; step++) {
            int s = (from + step) % state.seats;
            if (state.out[s] || state.folded[s]) {
                continue;
            }
            if (needsAction && state.allIn[s]) {
                continue;
            }
            return s;
        }
        return -1;
    }

    private static int nextLive(PokerState state, int from) {
        for (int step = 1; step <= state.seats; step++) {
            int s = (from + step) % state.seats;
            if (!state.out[s]) {
                return s;
            }
        }
        return from;
    }

    private void dealWhenReady(PokerState state) {
        for (int s = 0; s < state.seats; s++) {
            if (!state.out[s] && !state.acted[s]) {
                return;
            }
        }
        deal(state);
    }

    private static boolean rivalsCanAct(PokerState state, int seat) {
        for (int s = 0; s < state.seats; s++) {
            if (s != seat && !state.out[s] && !state.folded[s] && !state.allIn[s]) {
                return true;
            }
        }
        return false;
    }

    private static List<Integer> contenders(PokerState state) {
        List<Integer> seats = new ArrayList<>();
        for (int s = 0; s < state.seats; s++) {
            if (!state.out[s] && !state.folded[s]) {
                seats.add(s);
            }
        }
        return seats;
    }

    private void deal(PokerState state) {
        state.hand++;
        int level = blindUpHands == 0 ? 0 : (state.hand - 1) / blindUpHands;
        double cap = (double) startChips * state.seats;
        int big = (int) Math.round(Math.min(cap, bigBlind * Math.pow(1.5, level)) / 2) * 2;
        state.big = Math.max(2, big);
        state.small = state.big / 2;
        state.phase = PokerState.Phase.BETTING;
        state.shown = 0;
        state.street = 0;
        for (int s = 0; s < state.seats; s++) {
            state.folded[s] = state.out[s];
            state.allIn[s] = false;
            state.acted[s] = false;
            state.bet[s] = 0;
            state.committed[s] = 0;
            state.won[s] = 0;
            state.handScore[s] = 0;
            state.revealed[s] = false;
            state.lastAction[s] = null;
        }
        SplittableRandom shuffle = new SplittableRandom(state.seed * 31 + state.hand);
        state.deck = new int[52];
        for (int i = 0; i < 52; i++) {
            state.deck[i] = i;
        }
        for (int i = 51; i > 0; i--) {
            int j = shuffle.nextInt(i + 1);
            int t = state.deck[i];
            state.deck[i] = state.deck[j];
            state.deck[j] = t;
        }
        state.deckPos = 0;
        state.dealer = nextLive(state, state.dealer);
        boolean headsUp = live(state) == 2;
        int smallSeat = headsUp ? state.dealer : nextLive(state, state.dealer);
        int bigSeat = nextLive(state, smallSeat);
        for (int round = 0; round < 2; round++) {
            for (int step = 1; step <= state.seats; step++) {
                int s = (state.dealer + step) % state.seats;
                if (!state.out[s]) {
                    state.hole[s][round] = state.deck[state.deckPos++];
                }
            }
        }
        for (int i = 0; i < 5; i++) {
            state.board[i] = state.deck[state.deckPos++];
        }
        put(state, smallSeat, state.small);
        put(state, bigSeat, state.big);
        state.lastAction[smallSeat] = "small-blind";
        state.lastAction[bigSeat] = "big-blind";
        state.currentBet = state.big;
        state.minRaise = state.big;
        int first = next(state, bigSeat, true);
        state.toAct = first;
        if (first < 0 || roundDone(state)) {
            advance(state);
        }
    }

    private static boolean roundDone(PokerState state) {
        int canAct = 0;
        for (int s = 0; s < state.seats; s++) {
            if (state.out[s] || state.folded[s] || state.allIn[s]) {
                continue;
            }
            canAct++;
            if (!state.acted[s] && !(canAct == 1 && onlyOneCanAct(state) && state.bet[s] >= state.currentBet)) {
                return false;
            }
            if (state.bet[s] < state.currentBet) {
                return false;
            }
        }
        return true;
    }

    private static boolean onlyOneCanAct(PokerState state) {
        int count = 0;
        for (int s = 0; s < state.seats; s++) {
            if (!state.out[s] && !state.folded[s] && !state.allIn[s]) {
                count++;
            }
        }
        return count <= 1;
    }

    private void advance(PokerState state) {
        List<Integer> inHand = contenders(state);
        if (inHand.size() == 1) {
            int last = inHand.get(0);
            returnUncalled(state);
            int pot = state.pot();
            state.chips[last] += pot;
            state.won[last] = pot;
            endHand(state);
            return;
        }
        if (!roundDone(state)) {
            state.toAct = next(state, state.toAct, true);
            if (state.toAct >= 0) {
                return;
            }
        }
        while (true) {
            for (int s = 0; s < state.seats; s++) {
                state.bet[s] = 0;
                state.acted[s] = false;
            }
            state.currentBet = 0;
            state.minRaise = state.big;
            state.street++;
            if (state.street >= 4) {
                showdown(state);
                return;
            }
            state.shown = state.street == 1 ? 3 : state.street == 2 ? 4 : 5;
            if (onlyOneCanAct(state)) {
                continue;
            }
            state.toAct = next(state, state.dealer, true);
            return;
        }
    }

    private void showdown(PokerState state) {
        state.shown = 5;
        returnUncalled(state);
        List<Integer> contenders = contenders(state);
        for (int s : contenders) {
            int[] seven = new int[7];
            seven[0] = state.hole[s][0];
            seven[1] = state.hole[s][1];
            System.arraycopy(state.board, 0, seven, 2, 5);
            state.handScore[s] = Cards.best(seven);
            state.revealed[s] = true;
        }
        int[] committed = state.committed.clone();
        int previous = 0;
        List<Integer> topPot = contenders;
        List<Integer> levels = new ArrayList<>();
        for (int c : committed) {
            if (c > 0 && !levels.contains(c)) {
                levels.add(c);
            }
        }
        levels.sort(Integer::compare);
        for (int level : levels) {
            int portion = 0;
            for (int c : committed) {
                portion += Math.max(0, Math.min(c, level) - previous);
            }
            List<Integer> eligible = new ArrayList<>();
            int bestScore = -1;
            for (int s : contenders) {
                if (committed[s] >= level) {
                    if (state.handScore[s] > bestScore) {
                        bestScore = state.handScore[s];
                        eligible.clear();
                    }
                    if (state.handScore[s] == bestScore) {
                        eligible.add(s);
                    }
                }
            }
            if (eligible.isEmpty()) {
                eligible = topPot;
            }
            topPot = eligible;
            int share = portion / eligible.size();
            int rest = portion - share * eligible.size();
            for (int s : eligible) {
                state.chips[s] += share;
                state.won[s] += share;
            }
            int first = next(state, state.dealer, false);
            int lucky = eligible.contains(first) ? first : eligible.get(0);
            state.chips[lucky] += rest;
            state.won[lucky] += rest;
            previous = level;
        }
        endHand(state);
    }

    private void endHand(PokerState state) {
        for (int s = 0; s < state.seats; s++) {
            state.bet[s] = 0;
            state.acted[s] = false;
            if (!state.out[s] && state.chips[s] == 0) {
                state.out[s] = true;
            }
        }
        state.phase = PokerState.Phase.SHOWDOWN;
        state.toAct = -1;
        if (live(state) <= 1) {
            finish(state, "chips");
        } else if (state.hand >= maxHands && leaders(state) == 1) {
            finish(state, "hands");
        }
    }

    private static int leaders(PokerState state) {
        int most = Arrays.stream(state.chips).max().orElse(0);
        return (int) Arrays.stream(state.chips).filter(chips -> chips == most).count();
    }

    private static void returnUncalled(PokerState state) {
        int top = 0;
        int second = 0;
        int owner = -1;
        for (int s = 0; s < state.seats; s++) {
            if (state.committed[s] > top) {
                second = top;
                top = state.committed[s];
                owner = s;
            } else {
                second = Math.max(second, state.committed[s]);
            }
        }
        if (owner >= 0 && top > second && !state.out[owner] && !state.folded[owner]) {
            state.committed[owner] = second;
            state.chips[owner] += top - second;
        }
    }

    private static void finish(PokerState state, String reason) {
        int leader = -1;
        for (int s = 0; s < state.seats; s++) {
            if (!state.out[s] && (leader < 0 || state.chips[s] > state.chips[leader])) {
                leader = s;
            }
        }
        state.phase = PokerState.Phase.SHOWDOWN;
        state.outcome = Outcome.win(leader, reason);
    }
}
