package dev.glacierlabs.glaciertabletop.runtime.games.memory;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

public final class MemoryState extends TurnState {
    final int[] values;
    final int[] owner;
    final int first;
    final int[] peek;
    final int[] score;
    final int streak;

    MemoryState(int[] values, int[] owner, int first, int[] peek, int[] score, int streak, int turn, Outcome outcome) {
        super(turn, outcome);
        this.values = values;
        this.owner = owner;
        this.first = first;
        this.peek = peek;
        this.score = score;
        this.streak = streak;
    }

    public int cards() {
        return values.length;
    }

    public int value(int card) {
        return values[card];
    }

    public int owner(int card) {
        return owner[card];
    }

    public int first() {
        return first;
    }

    public boolean peeking(int card) {
        return peek != null && (peek[0] == card || peek[1] == card);
    }

    public boolean faceUp(int card) {
        return owner[card] >= 0 || first == card || peeking(card);
    }

    public int score(int seat) {
        return score[seat];
    }

    public int streak() {
        return streak;
    }
}
