package dev.glacierlabs.glaciertabletop.runtime.games.poker;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

public final class PokerState implements GameState {
    public enum Phase { BETTING, SHOWDOWN }

    int seats;
    int[] chips;
    boolean[] out;
    boolean[] folded;
    boolean[] allIn;
    boolean[] acted;
    int[] bet;
    int[] committed;
    int[][] hole;
    int[] board = new int[5];
    int shown;
    long seed;
    int[] deck;
    int deckPos;
    int dealer;
    int toAct;
    int street;
    int currentBet;
    int minRaise;
    int hand;
    int small;
    int big;
    Phase phase = Phase.BETTING;
    int[] won;
    int[] handScore;
    boolean[] revealed;
    String[] lastAction;
    Outcome outcome = Outcome.running();

    PokerState(int seats) {
        this.seats = seats;
        chips = new int[seats];
        out = new boolean[seats];
        folded = new boolean[seats];
        allIn = new boolean[seats];
        acted = new boolean[seats];
        bet = new int[seats];
        committed = new int[seats];
        hole = new int[seats][2];
        won = new int[seats];
        handScore = new int[seats];
        revealed = new boolean[seats];
        lastAction = new String[seats];
    }

    PokerState copy() {
        PokerState c = new PokerState(seats);
        c.chips = chips.clone();
        c.out = out.clone();
        c.folded = folded.clone();
        c.allIn = allIn.clone();
        c.acted = acted.clone();
        c.bet = bet.clone();
        c.committed = committed.clone();
        for (int s = 0; s < seats; s++) {
            c.hole[s] = hole[s].clone();
        }
        c.board = board.clone();
        c.shown = shown;
        c.seed = seed;
        c.deck = deck == null ? null : deck.clone();
        c.deckPos = deckPos;
        c.dealer = dealer;
        c.toAct = toAct;
        c.street = street;
        c.currentBet = currentBet;
        c.minRaise = minRaise;
        c.hand = hand;
        c.small = small;
        c.big = big;
        c.phase = phase;
        c.won = won.clone();
        c.handScore = handScore.clone();
        c.revealed = revealed.clone();
        c.lastAction = lastAction.clone();
        c.outcome = outcome;
        return c;
    }

    public int seats() {
        return seats;
    }

    public int chips(int seat) {
        return chips[seat];
    }

    public boolean out(int seat) {
        return out[seat];
    }

    public boolean folded(int seat) {
        return folded[seat];
    }

    public boolean allIn(int seat) {
        return allIn[seat];
    }

    public int bet(int seat) {
        return bet[seat];
    }

    public int pot() {
        int total = 0;
        for (int c : committed) {
            total += c;
        }
        return total;
    }

    public int hole(int seat, int index) {
        return hole[seat][index];
    }

    public int board(int index) {
        return board[index];
    }

    public int shown() {
        return shown;
    }

    public int dealer() {
        return dealer;
    }

    public int toCall(int seat) {
        return Math.max(0, currentBet - bet[seat]);
    }

    public int currentBet() {
        return currentBet;
    }

    public int hand() {
        return hand;
    }

    public int small() {
        return small;
    }

    public int big() {
        return big;
    }

    public Phase phase() {
        return phase;
    }

    public int won(int seat) {
        return won[seat];
    }

    public boolean revealed(int seat) {
        return revealed[seat];
    }

    public int handScore(int seat) {
        return handScore[seat];
    }

    public String lastAction(int seat) {
        return lastAction[seat];
    }

    public int street() {
        return street;
    }

    @Override
    public int turn() {
        if (outcome.kind() != Outcome.Kind.RUNNING) {
            return -1;
        }
        return phase == Phase.BETTING ? toAct : -1;
    }

    @Override
    public Outcome outcome() {
        return outcome;
    }
}
