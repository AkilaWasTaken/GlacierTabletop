package dev.glacierlabs.glaciertabletop.runtime.games.chess;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChessRulesTest {
    private static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    private final ChessRules rules = new ChessRules();

    private ChessState play(ChessState state, int... fromTo) {
        for (int index = 0; index < fromTo.length; index += 2) {
            int from = fromTo[index];
            int to = fromTo[index + 1];
            ChessState current = state;
            Move move = rules.legalMoves(current, current.turn()).stream()
                    .filter(candidate -> candidate.from() == from && candidate.to() == to)
                    .findFirst().orElseThrow(() -> new AssertionError("no move " + from + "->" + to));
            state = rules.apply(current, current.turn(), move);
        }
        return state;
    }

    private ChessState start() {
        return rules.start(2, new Random(1));
    }

    @Test
    void perftStart() {
        assertEquals(20, ChessRules.perft(start(), 1));
        assertEquals(400, ChessRules.perft(start(), 2));
        assertEquals(8902, ChessRules.perft(start(), 3));
    }

    @Test
    void perftKiwipete() {
        ChessState state = ChessRules.fromFen(KIWIPETE);
        assertEquals(48, ChessRules.perft(state, 1));
        assertEquals(2039, ChessRules.perft(state, 2));
        assertEquals(97862, ChessRules.perft(state, 3));
    }

    @Test
    void foolsMate() {
        ChessState state = play(start(), 53, 45, 12, 28, 54, 38, 3, 39);
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(1, state.outcome().winner());
        assertEquals("checkmate", state.outcome().reason());
    }

    @Test
    void stalemateDraws() {
        Outcome outcome = ChessRules.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").outcome();
        assertEquals(Outcome.Kind.DRAW, outcome.kind());
        assertEquals("stalemate", outcome.reason());
    }

    @Test
    void threefoldRepetitionDraws() {
        ChessState state = play(start(), 62, 45, 6, 21, 45, 62, 21, 6, 62, 45, 6, 21, 45, 62);
        assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
        state = play(state, 21, 6);
        assertEquals(Outcome.Kind.DRAW, state.outcome().kind());
        assertEquals("repetition", state.outcome().reason());
    }

    @Test
    void fiftyMoveDraws() {
        ChessState state = play(ChessRules.fromFen("4k3/8/8/8/8/8/8/R3K3 w - - 99 60"), 56, 48);
        assertEquals("fifty", state.outcome().reason());
    }

    @Test
    void insufficientMaterialDraws() {
        for (String fen : List.of("8/8/8/4k3/8/8/8/4K3 w - - 0 1", "8/8/8/4k3/8/8/8/3BK3 w - - 0 1",
                "8/8/8/4k3/8/8/8/3NK3 w - - 0 1")) {
            assertEquals("material", ChessRules.fromFen(fen).outcome().reason(), fen);
        }
        assertEquals(Outcome.Kind.RUNNING, ChessRules.fromFen("8/8/8/4k3/8/8/8/3RK3 w - - 0 1").outcome().kind());
    }

    @Test
    void stateReportsCheck() {
        ChessState state = play(start(), 52, 36, 13, 21);
        assertFalse(state.inCheck());
        state = play(state, 59, 31);
        assertTrue(state.inCheck());
        assertEquals(4, state.king(1));
    }

    @Test
    void promotionOffersFourPiecesAndAsksChoice() {
        ChessState state = ChessRules.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        List<Move> promotions = rules.legalMoves(state, 0).stream().filter(move -> move.from() == 8).toList();
        assertEquals(Set.of((int) 'q', (int) 'r', (int) 'b', (int) 'n'),
                promotions.stream().map(Move::extra).collect(Collectors.toSet()));
        assertTrue(promotions.stream().allMatch(rules::asksChoice));
        ChessState after = rules.apply(state, 0, promotions.stream().filter(move -> move.extra() == 'n').findFirst().orElseThrow());
        assertEquals('N', after.at(0));
    }

    @Test
    void castlingMovesTheRook() {
        ChessState state = ChessRules.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        state = play(state, 60, 62);
        assertEquals('K', state.at(62));
        assertEquals('R', state.at(61));
        assertEquals('.', state.at(63));
    }

    @Test
    void enPassantRemovesThePawn() {
        ChessState state = play(start(), 52, 36, 8, 16, 36, 28, 11, 27, 28, 19);
        assertEquals('P', state.at(19));
        assertEquals('.', state.at(27));
        assertEquals(ChessRules.EN_PASSANT, state.lastMove().kind());
    }

    @Test
    void sanNames() {
        ChessState start = start();
        Move knight = rules.legalMoves(start, 0).stream().filter(move -> move.from() == 62 && move.to() == 45).findFirst().orElseThrow();
        assertEquals("Nf3", ChessRules.san(start, knight));
        ChessState mate = play(start, 53, 45, 12, 28, 54, 38);
        Move queen = rules.legalMoves(mate, 1).stream().filter(move -> move.from() == 3 && move.to() == 39).findFirst().orElseThrow();
        assertEquals("Qh4#", ChessRules.san(mate, queen));
        ChessState castle = ChessRules.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        Move shortCastle = rules.legalMoves(castle, 0).stream().filter(move -> move.from() == 60 && move.to() == 62).findFirst().orElseThrow();
        assertEquals("O-O", ChessRules.san(castle, shortCastle));
        ChessState passant = play(start, 52, 36, 8, 16, 36, 28, 11, 27);
        Move capture = rules.legalMoves(passant, 0).stream().filter(move -> move.from() == 28 && move.to() == 19).findFirst().orElseThrow();
        assertEquals("exd6", ChessRules.san(passant, capture));
    }

    @Test
    void autoMoveIsLegal() {
        ChessState state = ChessRules.fromFen(KIWIPETE);
        Random random = new Random(4);
        for (int i = 0; i < 20; i++) {
            assertTrue(rules.legalMoves(state, 0).contains(rules.autoMove(state, 0, random)));
        }
    }

    @Test
    void aDoubleStepNobodyCanTakeStillCountsForRepetition() {
        ChessRules rules = new ChessRules();
        ChessState state = ChessRules.fromFen("4k1n1/8/8/8/8/8/4P3/4K1N1 w - - 0 1");
        String[] moves = {"e2e4", "g8f6", "g1f3", "f6g8", "f3g1", "g8f6", "g1f3", "f6g8", "f3g1"};
        for (String move : moves) {
            int from = ChessRules.cell(move.substring(0, 2));
            int to = ChessRules.cell(move.substring(2));
            state = rules.apply(state, state.turn(), Move.of(from, to));
        }
        assertEquals("repetition", state.outcome().reason());
    }
}
