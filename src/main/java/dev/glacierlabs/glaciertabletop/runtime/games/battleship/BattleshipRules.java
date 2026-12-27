package dev.glacierlabs.glaciertabletop.runtime.games.battleship;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class BattleshipRules implements GameRules<BattleshipState> {
    public static final int[] FLEET = {5, 4, 3, 3, 2};
    public static final int SIZE = 10;
    public static final int READY_CELL = 200;
    public static final int RESET_CELL = 201;
    public static final int ROTATE_CELL = 202;
    public static final int SCATTER_CELL = 203;
    public static final String PLACE = "place";
    public static final String READY = "ready";
    public static final String RESET = "reset";
    public static final String FIRE = "fire";
    public static final String ROTATE = "rotate";
    public static final String SCATTER = "scatter";
    private static final int PLACING_TURNS = 3;

    public static Move place(int cell, boolean down) {
        return new Move(PLACE, -1, cell, down ? 1 : 0);
    }

    public static Move ready() {
        return Move.button(READY, READY_CELL);
    }

    public static Move reset() {
        return Move.button(RESET, RESET_CELL);
    }

    public static Move rotate() {
        return Move.button(ROTATE, ROTATE_CELL);
    }

    public static Move scatter() {
        return Move.button(SCATTER, SCATTER_CELL);
    }

    public static Move fire(int cell) {
        return new Move(FIRE, -1, cell, 0);
    }

    @Override
    public int autoSteps() {
        return 30;
    }

    @Override
    public String id() {
        return "battleship";
    }

    @Override
    public BattleshipState start(int seats, Random random) {
        int[][] ships = new int[2][100];
        Arrays.fill(ships[0], -1);
        Arrays.fill(ships[1], -1);
        return new BattleshipState(ships, new boolean[2][100], new int[2], new boolean[2], new boolean[2], 0,
                Outcome.running(), -1, -1, random.nextLong());
    }

    @Override
    public boolean keepsClock(BattleshipState before, BattleshipState after, Move move) {
        return !before.firing();
    }

    @Override
    public int clock(BattleshipState state, int seat, int turnSeconds) {
        return state.firing() ? turnSeconds : turnSeconds * PLACING_TURNS;
    }

    @Override
    public List<Move> legalMoves(BattleshipState state, int seat) {
        if (state.outcome().kind() != Outcome.Kind.RUNNING) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        if (!state.firing()) {
            if (state.ready[seat]) {
                return List.of();
            }
            if (state.placed[seat] < FLEET.length) {
                int length = FLEET[state.placed[seat]];
                boolean down = state.down[seat];
                for (int cell = 0; cell < 100; cell++) {
                    if (fits(state.ships[seat], cell, length, down)) {
                        moves.add(place(cell, down));
                    }
                }
                moves.add(rotate());
            } else {
                moves.add(ready());
            }
            moves.add(scatter());
            if (state.placed[seat] > 0) {
                moves.add(reset());
            }
            return moves;
        }
        if (state.turn() != seat) {
            return List.of();
        }
        for (int cell = 0; cell < 100; cell++) {
            if (!state.shot[1 - seat][cell]) {
                moves.add(fire(cell));
            }
        }
        return moves;
    }

    static boolean fits(int[] ships, int cell, int length, boolean down) {
        int row = cell / SIZE;
        int column = cell % SIZE;
        if (down ? row + length > SIZE : column + length > SIZE) {
            return false;
        }
        for (int i = 0; i < length; i++) {
            if (ships[down ? cell + i * SIZE : cell + i] >= 0) {
                return false;
            }
        }
        return true;
    }

    private static void drop(int[] ships, int ship, Random random) {
        while (true) {
            int cell = random.nextInt(SIZE * SIZE);
            boolean down = random.nextBoolean();
            if (fits(ships, cell, FLEET[ship], down)) {
                for (int i = 0; i < FLEET[ship]; i++) {
                    ships[down ? cell + i * SIZE : cell + i] = ship;
                }
                return;
            }
        }
    }

    @Override
    public BattleshipState apply(BattleshipState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[][] ships = {state.ships[0].clone(), state.ships[1].clone()};
        boolean[][] shot = {state.shot[0].clone(), state.shot[1].clone()};
        int[] placed = state.placed.clone();
        boolean[] ready = state.ready.clone();
        boolean[] down = state.down.clone();
        int turn = state.turn;
        int target = -1;
        int shooter = -1;
        long seed = state.seed;
        Outcome outcome = Outcome.running();
        switch (move.kind()) {
            case PLACE -> {
                int length = FLEET[placed[seat]];
                for (int i = 0; i < length; i++) {
                    ships[seat][move.extra() == 1 ? move.to() + i * SIZE : move.to() + i] = placed[seat];
                }
                placed[seat]++;
            }
            case ROTATE -> down[seat] = !down[seat];
            case RESET -> {
                Arrays.fill(ships[seat], -1);
                placed[seat] = 0;
            }
            case SCATTER -> {
                Random random = new Random(state.seed + seat);
                Arrays.fill(ships[seat], -1);
                for (int ship = 0; ship < FLEET.length; ship++) {
                    drop(ships[seat], ship, random);
                }
                placed[seat] = FLEET.length;
                seed = random.nextLong();
            }
            case READY -> {
                ready[seat] = true;
                turn = 0;
            }
            default -> {
                int rival = 1 - seat;
                target = move.to();
                shooter = seat;
                shot[rival][target] = true;
                turn = ships[rival][target] >= 0 ? seat : rival;
                if (!afloat(ships[rival], shot[rival])) {
                    outcome = Outcome.win(seat, "fleet");
                }
            }
        }
        return new BattleshipState(ships, shot, placed, ready, down, turn, outcome, target, shooter, seed);
    }

    private static boolean afloat(int[] ships, boolean[] shot) {
        for (int cell = 0; cell < ships.length; cell++) {
            if (ships[cell] >= 0 && !shot[cell]) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Move autoMove(BattleshipState state, int seat, Random random) {
        if (!state.firing()) {
            if (state.placed[seat] >= FLEET.length) {
                return ready();
            }
            if (random.nextInt(3) == 0) {
                return rotate();
            }
            List<Move> places = new ArrayList<>(legalMoves(state, seat));
            places.removeIf(move -> !PLACE.equals(move.kind()));
            return places.isEmpty() ? rotate() : places.get(random.nextInt(places.size()));
        }
        int rival = 1 - seat;
        List<Move> follow = new ArrayList<>();
        for (int cell = 0; cell < 100; cell++) {
            int ship = state.ships[rival][cell];
            if (!state.shot[rival][cell] || ship < 0 || state.sunk(rival, ship)) {
                continue;
            }
            int row = cell / SIZE;
            int column = cell % SIZE;
            int[][] around = {{row - 1, column}, {row + 1, column}, {row, column - 1}, {row, column + 1}};
            for (int[] next : around) {
                if (next[0] >= 0 && next[0] < SIZE && next[1] >= 0 && next[1] < SIZE
                        && !state.shot[rival][next[0] * SIZE + next[1]]) {
                    follow.add(fire(next[0] * SIZE + next[1]));
                }
            }
        }
        List<Move> pool = follow.isEmpty() ? legalMoves(state, seat) : follow;
        return pool.get(random.nextInt(pool.size()));
    }
}
