package dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class DotsRules implements GameRules<DotsState> {
    public static final int N = 4;
    public static final int HORIZONTAL = (N + 1) * N;
    public static final int EDGES = 2 * HORIZONTAL;

    public static int top(int row, int column) {
        return row * N + column;
    }

    public static int left(int row, int column) {
        return HORIZONTAL + row * (N + 1) + column;
    }

    public static boolean horizontal(int edge) {
        return edge < HORIZONTAL;
    }

    static int[] sides(int box) {
        int row = box / N;
        int column = box % N;
        return new int[]{top(row, column), top(row + 1, column), left(row, column), left(row, column + 1)};
    }

    @Override
    public String id() {
        return "dotsandboxes";
    }

    @Override
    public DotsState start(int seats, Random random) {
        int[] edges = new int[EDGES];
        int[] boxes = new int[N * N];
        Arrays.fill(edges, -1);
        Arrays.fill(boxes, -1);
        return new DotsState(edges, boxes, 0, Outcome.running(), -1, List.of());
    }

    @Override
    public List<Move> legalMoves(DotsState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        List<Move> moves = new ArrayList<>();
        for (int edge = 0; edge < EDGES; edge++) {
            if (state.edge(edge) < 0) {
                moves.add(Move.at(edge));
            }
        }
        return moves;
    }

    @Override
    public DotsState apply(DotsState state, int seat, Move move) {
        if (state.turn() != seat || move.to() < 0 || move.to() >= EDGES || state.edge(move.to()) >= 0) {
            throw GameRules.illegal(move);
        }
        int[] edges = state.edges();
        int[] boxes = state.boxes();
        edges[move.to()] = seat;
        List<Integer> claimed = new ArrayList<>();
        for (int box = 0; box < N * N; box++) {
            if (boxes[box] < 0 && Arrays.stream(sides(box)).allMatch(edge -> edges[edge] >= 0)) {
                boxes[box] = seat;
                claimed.add(box);
            }
        }
        Outcome outcome = Outcome.running();
        if (Arrays.stream(edges).allMatch(edge -> edge >= 0)) {
            int a = 0;
            for (int owner : boxes) {
                if (owner == 0) {
                    a++;
                }
            }
            int b = N * N - a;
            outcome = a == b ? Outcome.draw("score") : Outcome.win(a > b ? 0 : 1, "score");
        }
        return new DotsState(edges, boxes, claimed.isEmpty() ? 1 - seat : seat, outcome, move.to(), claimed);
    }

    @Override
    public Move autoMove(DotsState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        List<Move> safe = new ArrayList<>();
        for (Move move : moves) {
            boolean completes = false;
            boolean gives = false;
            for (int box = 0; box < N * N; box++) {
                int[] sides = sides(box);
                if (state.box(box) >= 0 || Arrays.stream(sides).noneMatch(edge -> edge == move.to())) {
                    continue;
                }
                long drawn = Arrays.stream(sides).filter(edge -> state.edge(edge) >= 0).count();
                if (drawn == 3) {
                    completes = true;
                } else if (drawn == 2) {
                    gives = true;
                }
            }
            if (completes) {
                return move;
            }
            if (!gives) {
                safe.add(move);
            }
        }
        List<Move> pool = safe.isEmpty() ? moves : safe;
        return pool.get(random.nextInt(pool.size()));
    }

    @Override
    public int autoSteps() {
        return 16;
    }
}
