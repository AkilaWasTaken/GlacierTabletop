package dev.glacierlabs.glaciertabletop.runtime.games.chess;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Grid;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class ChessRules implements GameRules<ChessState> {
    public static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    public static final String CASTLE = "castle";
    public static final String EN_PASSANT = "enpassant";
    public static final String PROMOTE = "promote";
    private static final int WHITE_SHORT = 1;
    private static final int WHITE_LONG = 2;
    private static final int BLACK_SHORT = 4;
    private static final int BLACK_LONG = 8;
    private static final int[][] KNIGHT = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
    private static final int[][] KING = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
    private static final int[][] DIAGONAL = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
    private static final int[][] STRAIGHT = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    private static final char[] PROMOTIONS = {'q', 'r', 'b', 'n'};

    @Override
    public String id() {
        return "chess";
    }

    @Override
    public ChessState start(int seats, Random random) {
        return fromFen(START);
    }

    public static ChessState fromFen(String fen) {
        String[] parts = fen.trim().split("\\s+");
        char[] board = new char[64];
        int cell = 0;
        for (char symbol : parts[0].toCharArray()) {
            if (symbol == '/') {
                continue;
            }
            if (Character.isDigit(symbol)) {
                for (int i = 0; i < symbol - '0'; i++) {
                    board[cell++] = '.';
                }
            } else {
                board[cell++] = symbol;
            }
        }
        int side = parts.length > 1 && parts[1].equals("b") ? 1 : 0;
        int castling = 0;
        String rights = parts.length > 2 ? parts[2] : "-";
        castling |= rights.contains("K") ? WHITE_SHORT : 0;
        castling |= rights.contains("Q") ? WHITE_LONG : 0;
        castling |= rights.contains("k") ? BLACK_SHORT : 0;
        castling |= rights.contains("q") ? BLACK_LONG : 0;
        int passant = parts.length > 3 && !parts[3].equals("-") ? cell(parts[3]) : -1;
        int halfmove = parts.length > 4 ? Integer.parseInt(parts[4]) : 0;
        int fullmove = parts.length > 5 ? Integer.parseInt(parts[5]) : 1;
        ChessState raw = new ChessState(board, side, castling, passant, halfmove, fullmove, null, null,
                Outcome.running(), false, List.of());
        return evaluate(raw, List.of());
    }

    public static String square(int cell) {
        return "" + (char) ('a' + cell % 8) + (char) ('8' - cell / 8);
    }

    static int cell(String square) {
        return ('8' - square.charAt(1)) * 8 + (square.charAt(0) - 'a');
    }

    public static boolean white(char piece) {
        return Character.isUpperCase(piece);
    }

    static int owner(char piece) {
        return piece == '.' ? -1 : white(piece) ? 0 : 1;
    }

    @Override
    public List<Move> legalMoves(ChessState state, int seat) {
        if (state.turn() != seat) {
            return List.of();
        }
        return legal(state);
    }

    static List<Move> legal(ChessState state) {
        List<Move> moves = new ArrayList<>();
        for (Move move : pseudo(state)) {
            char[] board = make(state, move).board;
            if (!attacked(board, kingOf(board, state.side), 1 - state.side)) {
                moves.add(move);
            }
        }
        return moves;
    }

    static int kingOf(char[] board, int seat) {
        char wanted = seat == 0 ? 'K' : 'k';
        for (int cell = 0; cell < 64; cell++) {
            if (board[cell] == wanted) {
                return cell;
            }
        }
        return -1;
    }

    private static List<Move> pseudo(ChessState state) {
        List<Move> moves = new ArrayList<>();
        char[] board = state.board;
        int side = state.side;
        for (int from = 0; from < 64; from++) {
            char piece = board[from];
            if (owner(piece) != side) {
                continue;
            }
            int row = from / 8;
            int column = from % 8;
            switch (Character.toLowerCase(piece)) {
                case 'p' -> pawn(state, from, moves);
                case 'n' -> jumps(board, side, from, row, column, KNIGHT, moves);
                case 'b' -> slides(board, side, from, row, column, DIAGONAL, moves);
                case 'r' -> slides(board, side, from, row, column, STRAIGHT, moves);
                case 'q' -> {
                    slides(board, side, from, row, column, DIAGONAL, moves);
                    slides(board, side, from, row, column, STRAIGHT, moves);
                }
                case 'k' -> {
                    jumps(board, side, from, row, column, KING, moves);
                    castles(state, from, moves);
                }
                default -> {
                }
            }
        }
        return moves;
    }

    private static void pawn(ChessState state, int from, List<Move> moves) {
        char[] board = state.board;
        int side = state.side;
        int direction = side == 0 ? -1 : 1;
        int row = from / 8;
        int column = from % 8;
        int startRow = side == 0 ? 6 : 1;
        int lastRow = side == 0 ? 0 : 7;
        int ahead = row + direction;
        if (!Grid.inside(ahead, column, 8, 8)) {
            return;
        }
        if (board[ahead * 8 + column] == '.') {
            pawnTo(from, ahead * 8 + column, ahead == lastRow, moves);
            int twice = row + 2 * direction;
            if (row == startRow && board[twice * 8 + column] == '.') {
                moves.add(Move.of(from, twice * 8 + column));
            }
        }
        for (int dc : new int[]{-1, 1}) {
            int c = column + dc;
            if (!Grid.inside(ahead, c, 8, 8)) {
                continue;
            }
            int to = ahead * 8 + c;
            if (owner(board[to]) == 1 - side) {
                pawnTo(from, to, ahead == lastRow, moves);
            } else if (to == state.passant) {
                moves.add(new Move(EN_PASSANT, from, to, 0));
            }
        }
    }

    private static void pawnTo(int from, int to, boolean promotes, List<Move> moves) {
        if (!promotes) {
            moves.add(Move.of(from, to));
            return;
        }
        for (char piece : PROMOTIONS) {
            moves.add(new Move(PROMOTE, from, to, piece));
        }
    }

    private static void jumps(char[] board, int side, int from, int row, int column, int[][] offsets, List<Move> moves) {
        for (int[] offset : offsets) {
            int r = row + offset[0];
            int c = column + offset[1];
            if (Grid.inside(r, c, 8, 8) && owner(board[r * 8 + c]) != side) {
                moves.add(Move.of(from, r * 8 + c));
            }
        }
    }

    private static void slides(char[] board, int side, int from, int row, int column, int[][] directions, List<Move> moves) {
        for (int[] direction : directions) {
            int r = row + direction[0];
            int c = column + direction[1];
            while (Grid.inside(r, c, 8, 8)) {
                int owner = owner(board[r * 8 + c]);
                if (owner == side) {
                    break;
                }
                moves.add(Move.of(from, r * 8 + c));
                if (owner >= 0) {
                    break;
                }
                r += direction[0];
                c += direction[1];
            }
        }
    }

    private static void castles(ChessState state, int from, List<Move> moves) {
        char[] board = state.board;
        int side = state.side;
        int home = side == 0 ? 60 : 4;
        if (from != home || attacked(board, home, 1 - side)) {
            return;
        }
        int shortRight = side == 0 ? WHITE_SHORT : BLACK_SHORT;
        int longRight = side == 0 ? WHITE_LONG : BLACK_LONG;
        char rook = side == 0 ? 'R' : 'r';
        if ((state.castling & shortRight) != 0 && board[home + 3] == rook && board[home + 1] == '.'
                && board[home + 2] == '.' && !attacked(board, home + 1, 1 - side) && !attacked(board, home + 2, 1 - side)) {
            moves.add(new Move(CASTLE, home, home + 2, 0));
        }
        if ((state.castling & longRight) != 0 && board[home - 4] == rook && board[home - 1] == '.'
                && board[home - 2] == '.' && board[home - 3] == '.' && !attacked(board, home - 1, 1 - side)
                && !attacked(board, home - 2, 1 - side)) {
            moves.add(new Move(CASTLE, home, home - 2, 0));
        }
    }

    static boolean attacked(char[] board, int cell, int by) {
        int row = cell / 8;
        int column = cell % 8;
        int pawnRow = by == 0 ? row + 1 : row - 1;
        char pawn = by == 0 ? 'P' : 'p';
        for (int dc : new int[]{-1, 1}) {
            if (Grid.inside(pawnRow, column + dc, 8, 8) && board[pawnRow * 8 + column + dc] == pawn) {
                return true;
            }
        }
        if (hits(board, row, column, KNIGHT, by == 0 ? 'N' : 'n') || hits(board, row, column, KING, by == 0 ? 'K' : 'k')) {
            return true;
        }
        return rays(board, row, column, DIAGONAL, by == 0 ? 'B' : 'b', by == 0 ? 'Q' : 'q')
                || rays(board, row, column, STRAIGHT, by == 0 ? 'R' : 'r', by == 0 ? 'Q' : 'q');
    }

    private static boolean hits(char[] board, int row, int column, int[][] offsets, char piece) {
        for (int[] offset : offsets) {
            int r = row + offset[0];
            int c = column + offset[1];
            if (Grid.inside(r, c, 8, 8) && board[r * 8 + c] == piece) {
                return true;
            }
        }
        return false;
    }

    private static boolean rays(char[] board, int row, int column, int[][] directions, char slider, char queen) {
        for (int[] direction : directions) {
            int r = row + direction[0];
            int c = column + direction[1];
            while (Grid.inside(r, c, 8, 8)) {
                char piece = board[r * 8 + c];
                if (piece != '.') {
                    if (piece == slider || piece == queen) {
                        return true;
                    }
                    break;
                }
                r += direction[0];
                c += direction[1];
            }
        }
        return false;
    }

    static ChessState make(ChessState state, Move move) {
        char[] board = state.board.clone();
        char piece = board[move.from()];
        boolean capture = board[move.to()] != '.';
        board[move.from()] = '.';
        board[move.to()] = piece;
        int side = state.side;
        switch (move.kind()) {
            case EN_PASSANT -> {
                board[(move.from() / 8) * 8 + move.to() % 8] = '.';
                capture = true;
            }
            case CASTLE -> {
                boolean kingSide = move.to() > move.from();
                int rookFrom = kingSide ? move.from() + 3 : move.from() - 4;
                int rookTo = kingSide ? move.from() + 1 : move.from() - 1;
                board[rookTo] = board[rookFrom];
                board[rookFrom] = '.';
            }
            case PROMOTE -> board[move.to()] = side == 0 ? Character.toUpperCase((char) move.extra()) : (char) move.extra();
            default -> {
            }
        }
        int castling = state.castling;
        if (piece == 'K') {
            castling &= ~(WHITE_SHORT | WHITE_LONG);
        } else if (piece == 'k') {
            castling &= ~(BLACK_SHORT | BLACK_LONG);
        }
        for (int corner : new int[]{move.from(), move.to()}) {
            switch (corner) {
                case 63 -> castling &= ~WHITE_SHORT;
                case 56 -> castling &= ~WHITE_LONG;
                case 7 -> castling &= ~BLACK_SHORT;
                case 0 -> castling &= ~BLACK_LONG;
                default -> {
                }
            }
        }
        boolean pawnMove = Character.toLowerCase(piece) == 'p';
        boolean leapt = pawnMove && Math.abs(move.to() - move.from()) == 16 && beside(board, move.to(), side == 0 ? 'p' : 'P');
        int passant = leapt ? (move.to() + move.from()) / 2 : -1;
        int halfmove = pawnMove || capture ? 0 : state.halfmove + 1;
        int fullmove = side == 1 ? state.fullmove + 1 : state.fullmove;
        return new ChessState(board, 1 - side, castling, passant, halfmove, fullmove, state, move,
                Outcome.running(), false, state.history);
    }

    private static boolean beside(char[] board, int cell, char pawn) {
        return cell % 8 > 0 && board[cell - 1] == pawn || cell % 8 < 7 && board[cell + 1] == pawn;
    }

    @Override
    public ChessState apply(ChessState state, int seat, Move move) {
        if (!legalMoves(state, seat).contains(move)) {
            throw GameRules.illegal(move);
        }
        List<String> history = new ArrayList<>(state.history);
        history.add(san(state, move));
        return evaluate(make(state, move), history);
    }

    private static ChessState evaluate(ChessState raw, List<String> history) {
        boolean check = attacked(raw.board, kingOf(raw.board, raw.side), 1 - raw.side);
        ChessState probe = new ChessState(raw.board, raw.side, raw.castling, raw.passant, raw.halfmove, raw.fullmove,
                raw.previous, raw.last, Outcome.running(), check, history);
        Outcome outcome = Outcome.running();
        if (legal(probe).isEmpty()) {
            outcome = check ? Outcome.win(1 - raw.side, "checkmate") : Outcome.draw("stalemate");
        } else if (raw.halfmove >= 100) {
            outcome = Outcome.draw("fifty");
        } else if (repetitions(probe) >= 3) {
            outcome = Outcome.draw("repetition");
        } else if (insufficient(raw.board)) {
            outcome = Outcome.draw("material");
        }
        return new ChessState(raw.board, raw.side, raw.castling, raw.passant, raw.halfmove, raw.fullmove,
                raw.previous, raw.last, outcome, check, List.copyOf(history));
    }

    private static int repetitions(ChessState state) {
        String key = state.key();
        int count = 1;
        ChessState earlier = state.previous;
        int steps = state.halfmove;
        while (earlier != null && steps-- > 0) {
            if (earlier.key().equals(key)) {
                count++;
            }
            earlier = earlier.previous;
        }
        return count;
    }

    private static boolean insufficient(char[] board) {
        int minors = 0;
        for (char piece : board) {
            switch (Character.toLowerCase(piece)) {
                case 'p', 'r', 'q' -> {
                    return false;
                }
                case 'b', 'n' -> minors++;
                default -> {
                }
            }
        }
        return minors <= 1;
    }

    public static String san(ChessState state, Move move) {
        String text;
        if (CASTLE.equals(move.kind())) {
            text = move.to() > move.from() ? "O-O" : "O-O-O";
        } else {
            char piece = Character.toUpperCase(state.board[move.from()]);
            boolean capture = state.board[move.to()] != '.' || EN_PASSANT.equals(move.kind());
            StringBuilder builder = new StringBuilder();
            if (piece == 'P') {
                if (capture) {
                    builder.append(square(move.from()).charAt(0));
                }
            } else {
                builder.append(piece);
                boolean sameFile = false;
                boolean sameRank = false;
                boolean other = false;
                for (Move rival : legal(state)) {
                    if (rival.to() == move.to() && rival.from() != move.from()
                            && Character.toUpperCase(state.board[rival.from()]) == piece) {
                        other = true;
                        sameFile |= rival.from() % 8 == move.from() % 8;
                        sameRank |= rival.from() / 8 == move.from() / 8;
                    }
                }
                if (other) {
                    String from = square(move.from());
                    builder.append(!sameFile ? from.substring(0, 1) : !sameRank ? from.substring(1) : from);
                }
            }
            if (capture) {
                builder.append('x');
            }
            builder.append(square(move.to()));
            if (PROMOTE.equals(move.kind())) {
                builder.append('=').append(Character.toUpperCase((char) move.extra()));
            }
            text = builder.toString();
        }
        ChessState after = make(state, move);
        if (attacked(after.board, kingOf(after.board, after.side), state.side)) {
            text += legal(after).isEmpty() ? "#" : "+";
        }
        return text;
    }

    @Override
    public boolean asksChoice(Move move) {
        return PROMOTE.equals(move.kind());
    }

    @Override
    public Move autoMove(ChessState state, int seat, Random random) {
        List<Move> moves = legalMoves(state, seat);
        Move best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Move move : moves) {
            int score = random.nextInt(10);
            ChessState after = make(state, move);
            if (attacked(after.board, kingOf(after.board, after.side), seat) && legal(after).isEmpty()) {
                return move;
            }
            score += 10 * value(state.board[move.to()]);
            if (PROMOTE.equals(move.kind())) {
                score += 10 * value((char) move.extra());
            }
            if (attacked(after.board, move.to(), 1 - seat)) {
                score -= 10 * value(after.board[move.to()]);
            }
            if (score > bestScore) {
                bestScore = score;
                best = move;
            }
        }
        return best;
    }

    private static int value(char piece) {
        return switch (Character.toLowerCase(piece)) {
            case 'p' -> 1;
            case 'n', 'b' -> 3;
            case 'r' -> 5;
            case 'q' -> 9;
            default -> 0;
        };
    }

    public static long perft(ChessState state, int depth) {
        if (depth == 0) {
            return 1;
        }
        List<Move> moves = legal(state);
        if (depth == 1) {
            return moves.size();
        }
        long total = 0;
        for (Move move : moves) {
            total += perft(make(state, move), depth - 1);
        }
        return total;
    }
}
