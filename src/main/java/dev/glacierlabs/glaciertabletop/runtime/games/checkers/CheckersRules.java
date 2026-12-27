package dev.glacierlabs.glaciertabletop.runtime.games.checkers;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Grid;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class CheckersRules implements GameRules<CheckersState> {
    public static final int SIZE = 8;
    public static final int MAN_0 = 0;
    public static final int MAN_1 = 1;
    public static final int KING_0 = 2;
    public static final int KING_1 = 3;
    public static final String JUMP = "jump";
    public static final int QUIET_PLIES = 40;

    public static int owner(int piece) {
        return piece % 2;
    }

    public static boolean king(int piece) {
        return piece >= 2;
    }

    @Override
    public int autoSteps() {
        return 12;
    }

    @Override
    public String id() {
        return "checkers";
    }

    @Override
    public CheckersState start(int seats, Random random) {
        int[] cells = new int[SIZE * SIZE];
        Arrays.fill(cells, -1);
        for (int cell = 0; cell < cells.length; cell++) {
            int row = cell / SIZE;
            if ((row + cell % SIZE) % 2 == 1) {
                if (row <= 2) {
                    cells[cell] = MAN_1;
                } else if (row >= 5) {
                    cells[cell] = MAN_0;
                }
            }
        }
        return new CheckersState(cells, 0, Outcome.running(), -1, 0, null);
    }

    static CheckersState position(int[] cells, int turn) {
        return new CheckersState(cells.clone(), turn, Outcome.running(), -1, 0, null);
    }

    @Override
    public List<Move> legalMoves(CheckersState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        int[] cells = state.cells();
        if (state.pendingFrom() >= 0) {
            return jumps(cells, state.pendingFrom());
        }
        return movesFor(cells, seat);
    }

    private static List<Move> movesFor(int[] cells, int seat) {
        List<Move> jumps = new ArrayList<>();
        List<Move> steps = new ArrayList<>();
        for (int cell = 0; cell < cells.length; cell++) {
            if (cells[cell] >= 0 && owner(cells[cell]) == seat) {
                jumps.addAll(jumps(cells, cell));
                steps.addAll(steps(cells, cell));
            }
        }
        return jumps.isEmpty() ? steps : jumps;
    }

    private static int[] rowDirections(int piece) {
        if (king(piece)) {
            return new int[]{-1, 1};
        }
        return owner(piece) == 0 ? new int[]{-1} : new int[]{1};
    }

    private static List<Move> steps(int[] cells, int from) {
        List<Move> moves = new ArrayList<>();
        int row = from / SIZE;
        int column = from % SIZE;
        for (int dr : rowDirections(cells[from])) {
            for (int dc : new int[]{-1, 1}) {
                int r = row + dr;
                int c = column + dc;
                if (Grid.inside(r, c, SIZE, SIZE) && cells[r * SIZE + c] < 0) {
                    moves.add(Move.of(from, r * SIZE + c));
                }
            }
        }
        return moves;
    }

    private static List<Move> jumps(int[] cells, int from) {
        List<Move> moves = new ArrayList<>();
        int piece = cells[from];
        int row = from / SIZE;
        int column = from % SIZE;
        for (int dr : rowDirections(piece)) {
            for (int dc : new int[]{-1, 1}) {
                int overRow = row + dr;
                int overColumn = column + dc;
                int r = row + 2 * dr;
                int c = column + 2 * dc;
                if (!Grid.inside(r, c, SIZE, SIZE)) {
                    continue;
                }
                int over = cells[overRow * SIZE + overColumn];
                if (over >= 0 && owner(over) != owner(piece) && cells[r * SIZE + c] < 0) {
                    moves.add(new Move(JUMP, from, r * SIZE + c, overRow * SIZE + overColumn));
                }
            }
        }
        return moves;
    }

    @Override
    public CheckersState apply(CheckersState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[] cells = state.cells();
        int piece = cells[move.from()];
        cells[move.from()] = -1;
        boolean capture = JUMP.equals(move.kind());
        if (capture) {
            cells[move.extra()] = -1;
        }
        int row = move.to() / SIZE;
        boolean promoted = !king(piece) && (seat == 0 ? row == 0 : row == SIZE - 1);
        cells[move.to()] = promoted ? piece + 2 : piece;
        int quiet = capture || !king(piece) ? 0 : state.quiet() + 1;
        if (capture && !promoted && !jumps(cells, move.to()).isEmpty()) {
            return new CheckersState(cells, seat, Outcome.running(), move.to(), quiet, move);
        }
        int next = 1 - seat;
        Outcome outcome = Outcome.running();
        if (movesFor(cells, next).isEmpty()) {
            outcome = Outcome.win(seat, "blocked");
        } else if (quiet >= QUIET_PLIES) {
            outcome = Outcome.draw("quiet");
        }
        return new CheckersState(cells, next, outcome, -1, quiet, move);
    }

    @Override
    public Move autoMove(CheckersState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        List<Move> safe = new ArrayList<>();
        for (Move move : moves) {
            CheckersState after = apply(state, seat, move);
            if (after.turn() == seat || movesFor(after.cells(), 1 - seat).stream().noneMatch(
                    reply -> JUMP.equals(reply.kind()) && reply.extra() == move.to())) {
                safe.add(move);
            }
        }
        List<Move> pool = safe.isEmpty() ? moves : safe;
        return pool.get(random.nextInt(pool.size()));
    }
}
