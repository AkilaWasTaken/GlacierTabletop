package dev.glacierlabs.glaciertabletop.runtime.games.battleship;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;
import java.util.stream.IntStream;

public final class BattleshipState implements GameState {
    public static final int WATER = 0;
    public static final int SHIP = 1;
    public static final int MISS = 2;
    public static final int HIT = 3;
    public static final int SUNK = 4;

    final int[][] ships;
    final boolean[][] shot;
    final int[] placed;
    final boolean[] ready;
    final boolean[] down;
    final int turn;
    final Outcome outcome;
    final int lastShot;
    final int lastShooter;
    final long seed;

    BattleshipState(int[][] ships, boolean[][] shot, int[] placed, boolean[] ready, boolean[] down, int turn,
                    Outcome outcome, int lastShot, int lastShooter, long seed) {
        this.ships = ships;
        this.shot = shot;
        this.placed = placed;
        this.ready = ready;
        this.down = down;
        this.turn = turn;
        this.outcome = outcome;
        this.lastShot = lastShot;
        this.lastShooter = lastShooter;
        this.seed = seed;
    }

    public boolean firing() {
        return ready[0] && ready[1];
    }

    public boolean ready(int seat) {
        return ready[seat];
    }

    public boolean down(int seat) {
        return down[seat];
    }

    public int placed(int seat) {
        return placed[seat];
    }

    public int lastShot() {
        return lastShot;
    }

    public int lastShooter() {
        return lastShooter;
    }

    public BattleshipView view(int seat) {
        int rival = 1 - seat;
        int[] own = new int[100];
        int[] target = new int[100];
        for (int cell = 0; cell < 100; cell++) {
            own[cell] = mark(seat, cell, true);
            target[cell] = mark(rival, cell, false);
        }
        int next = placed[seat] < BattleshipRules.FLEET.length ? BattleshipRules.FLEET[placed[seat]] : 0;
        return new BattleshipView(own, target, next, ready[seat]);
    }

    public int[] sea(int owner, boolean showShips) {
        int[] cells = new int[100];
        for (int cell = 0; cell < 100; cell++) {
            cells[cell] = mark(owner, cell, showShips);
        }
        return cells;
    }

    private int mark(int owner, int cell, boolean showShips) {
        int ship = ships[owner][cell];
        boolean hitHere = shot[owner][cell];
        if (ship >= 0 && sunk(owner, ship)) {
            return SUNK;
        }
        if (hitHere) {
            return ship >= 0 ? HIT : MISS;
        }
        return ship >= 0 && showShips ? SHIP : WATER;
    }

    public List<Integer> cells(int owner, int ship) {
        return IntStream.range(0, 100).filter(cell -> ships[owner][cell] == ship).boxed().toList();
    }

    public boolean sunk(int owner, int ship) {
        for (int cell = 0; cell < 100; cell++) {
            if (ships[owner][cell] == ship && !shot[owner][cell]) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int turn() {
        if (outcome.kind() != Outcome.Kind.RUNNING || !firing()) {
            return -1;
        }
        return turn;
    }

    @Override
    public Outcome outcome() {
        return outcome;
    }
}
