package dev.glacierlabs.glaciertabletop.runtime.games.reversi;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Grid;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class ReversiRules implements GameRules<ReversiState> {
    public static final int SIZE = 8;
    private static final int[][] DIRECTIONS = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
    private static final int[] CORNERS = {0, 7, 56, 63};

    @Override
    public String id() {
        return "reversi";
    }

    @Override
    public ReversiState start(int seats, Random random) {
        int[] cells = new int[SIZE * SIZE];
        Arrays.fill(cells, -1);
        cells[27] = 1;
        cells[28] = 0;
        cells[35] = 0;
        cells[36] = 1;
        return new ReversiState(cells, 0, Outcome.running(), -1, List.of(), false);
    }

    static ReversiState position(int[] cells, int turn) {
        return new ReversiState(cells.clone(), turn, Outcome.running(), -1, List.of(), false);
    }

    @Override
    public List<Move> legalMoves(ReversiState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        return movesFor(state.cells(), seat);
    }

    private static List<Move> movesFor(int[] cells, int seat) {
        List<Move> moves = new ArrayList<>();
        for (int cell = 0; cell < cells.length; cell++) {
            if (cells[cell] < 0 && !flips(cells, seat, cell).isEmpty()) {
                moves.add(Move.at(cell));
            }
        }
        return moves;
    }

    static List<Integer> flips(int[] cells, int seat, int cell) {
        List<Integer> flipped = new ArrayList<>();
        int row = cell / SIZE;
        int column = cell % SIZE;
        for (int[] direction : DIRECTIONS) {
            List<Integer> line = new ArrayList<>();
            int r = row + direction[0];
            int c = column + direction[1];
            while (Grid.inside(r, c, SIZE, SIZE) && cells[r * SIZE + c] == 1 - seat) {
                line.add(r * SIZE + c);
                r += direction[0];
                c += direction[1];
            }
            if (!line.isEmpty() && Grid.inside(r, c, SIZE, SIZE) && cells[r * SIZE + c] == seat) {
                flipped.addAll(line);
            }
        }
        flipped.sort((a, b) -> Integer.compare(distance(cell, a), distance(cell, b)));
        return flipped;
    }

    private static int distance(int from, int to) {
        return Math.max(Math.abs(from / SIZE - to / SIZE), Math.abs(from % SIZE - to % SIZE));
    }

    @Override
    public ReversiState apply(ReversiState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        int[] cells = state.cells();
        List<Integer> flipped = flips(cells, seat, move.to());
        cells[move.to()] = seat;
        for (int cell : flipped) {
            cells[cell] = seat;
        }
        int next = 1 - seat;
        boolean passed = false;
        Outcome outcome = Outcome.running();
        if (movesFor(cells, next).isEmpty()) {
            if (movesFor(cells, seat).isEmpty()) {
                outcome = byCount(cells);
            } else {
                next = seat;
                passed = true;
            }
        }
        return new ReversiState(cells, next, outcome, move.to(), flipped, passed);
    }

    private static Outcome byCount(int[] cells) {
        int black = 0;
        int white = 0;
        for (int cell : cells) {
            if (cell == 0) {
                black++;
            } else if (cell == 1) {
                white++;
            }
        }
        return black == white ? Outcome.draw("count") : Outcome.win(black > white ? 0 : 1, "count");
    }

    @Override
    public Move autoMove(ReversiState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        for (int corner : CORNERS) {
            for (Move move : moves) {
                if (move.to() == corner) {
                    return move;
                }
            }
        }
        int[] cells = state.cells();
        Move best = moves.get(random.nextInt(moves.size()));
        int most = flips(cells, seat, best.to()).size();
        for (Move move : moves) {
            int size = flips(cells, seat, move.to()).size();
            if (size > most) {
                best = move;
                most = size;
            }
        }
        return best;
    }
}
