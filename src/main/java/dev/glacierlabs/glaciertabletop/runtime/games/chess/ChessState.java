package dev.glacierlabs.glaciertabletop.runtime.games.chess;

import dev.glacierlabs.glaciertabletop.runtime.games.TurnState;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;

import java.util.List;

public final class ChessState extends TurnState {
    final char[] board;
    final int side;
    final int castling;
    final int passant;
    final int halfmove;
    final int fullmove;
    final ChessState previous;
    final Move last;
    final boolean check;
    final List<String> history;

    ChessState(char[] board, int side, int castling, int passant, int halfmove, int fullmove, ChessState previous,
               Move last, Outcome outcome, boolean check, List<String> history) {
        super(side, outcome);
        this.board = board;
        this.side = side;
        this.castling = castling;
        this.passant = passant;
        this.halfmove = halfmove;
        this.fullmove = fullmove;
        this.previous = previous;
        this.last = last;
        this.check = check;
        this.history = history;
    }

    public char at(int cell) {
        return board[cell];
    }

    public boolean inCheck() {
        return check;
    }

    public Move lastMove() {
        return last;
    }

    public List<String> history() {
        return history;
    }

    public int king(int seat) {
        return ChessRules.kingOf(board, seat);
    }

    public int sideToMove() {
        return side;
    }

    String key() {
        return new String(board) + side + castling + passant;
    }
}
