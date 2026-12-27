package dev.glacierlabs.glaciertabletop.runtime.games.poker;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PokerRulesTest {
    private static int card(int rank, int suit) {
        return rank * 4 + suit;
    }

    @Test
    void handRanksOrderCorrectly() {
        int royal = Cards.five(new int[]{card(12, 0), card(11, 0), card(10, 0), card(9, 0), card(8, 0)});
        int quads = Cards.five(new int[]{card(3, 0), card(3, 1), card(3, 2), card(3, 3), card(8, 0)});
        int full = Cards.five(new int[]{card(3, 0), card(3, 1), card(3, 2), card(5, 3), card(5, 0)});
        int wheel = Cards.five(new int[]{card(12, 0), card(0, 1), card(1, 2), card(2, 3), card(3, 0)});
        int six = Cards.five(new int[]{card(0, 0), card(1, 1), card(2, 2), card(3, 3), card(4, 0)});
        int pairAces = Cards.five(new int[]{card(12, 0), card(12, 1), card(2, 2), card(5, 3), card(7, 0)});
        int pairKings = Cards.five(new int[]{card(11, 0), card(11, 1), card(10, 2), card(9, 3), card(7, 0)});
        assertTrue(royal > quads && quads > full && full > six && six > wheel && wheel > pairAces && pairAces > pairKings);
        assertEquals(4, Cards.category(wheel));
    }

    @Test
    void chipsAreConservedThroughRandomPlay() {
        PokerRules rules = new PokerRules(1000, 20, 3, 60, 6);
        for (int players = 2; players <= 6; players++) {
            Random random = new Random(players);
            PokerState state = rules.start(players, random);
            int guard = 0;
            while (!state.finished() && guard++ < 20000) {
                int seat = state.turn();
                if (seat < 0) {
                    state = rules.apply(state, waiting(rules, state), new Move(PokerRules.ACT, -1, PokerRules.DEAL, 0));
                    continue;
                }
                List<Move> moves = rules.legalMoves(state, seat);
                state = rules.apply(state, seat, moves.get(random.nextInt(moves.size())));
                int total = 0;
                for (int s = 0; s < players; s++) {
                    total += state.chips(s);
                }
                assertEquals(players * 1000, total + state.pot() - (state.phase() == PokerState.Phase.SHOWDOWN ? state.pot() : 0),
                        "chips leak with " + players + " players");
            }
            assertTrue(state.finished(), players + " players never finished");
        }
    }

    private static int waiting(PokerRules rules, PokerState state) {
        for (int s = 0; s < state.seats(); s++) {
            if (!rules.legalMoves(state, s).isEmpty()) {
                return s;
            }
        }
        throw new AssertionError("nobody can deal the next hand");
    }

    @Test
    void foldingHandsThePotOver() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.start(2, new Random(4));
        int seat = state.turn();
        state = rules.apply(state, seat, new Move(PokerRules.ACT, -1, PokerRules.FOLD, 0));
        assertEquals(PokerState.Phase.SHOWDOWN, state.phase());
        assertEquals(1010, state.chips(1 - seat));
    }

    @Test
    void leavingWithTwoEndsTheGame() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.leave(rules.start(2, new Random(4)), 0);
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(1, state.outcome().winner());
    }

    @Test
    void leavingWithThreeKeepsPlaying() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.leave(rules.start(3, new Random(4)), 1);
        assertEquals(Outcome.Kind.RUNNING, state.outcome().kind());
        assertTrue(state.out(1));
    }

    @Test
    void nextHandWaitsForEveryone() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.start(3, new Random(4));
        while (state.phase() == PokerState.Phase.BETTING) {
            int seat = state.turn();
            List<Move> moves = rules.legalMoves(state, seat);
            state = rules.apply(state, seat, moves.get(0));
        }
        int hand = state.hand();
        Move deal = new Move(PokerRules.ACT, -1, PokerRules.DEAL, 0);
        state = rules.apply(state, 0, deal);
        state = rules.apply(state, 1, deal);
        assertEquals(hand, state.hand());
        assertTrue(rules.legalMoves(state, 0).isEmpty());
        state = rules.apply(state, 2, deal);
        assertEquals(hand + 1, state.hand());
    }

    @Test
    void noRaiseWhenNobodyCanAnswer() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.start(2, new Random(4));
        int seat = state.turn();
        Move all = rules.legalMoves(state, seat).stream().filter(move -> move.to() == PokerRules.ALL_IN).findFirst().orElseThrow();
        state = rules.apply(state, seat, all);
        assertEquals(List.of(PokerRules.FOLD, PokerRules.CALL), rules.legalMoves(state, 1 - seat).stream().map(Move::to).toList());
    }

    @Test
    void leavingOutOfTurnKeepsTheSameSeatToAct() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.start(4, new Random(4));
        int turn = state.turn();
        int other = (turn + 2) % 4;
        assertEquals(turn, rules.leave(state, other).turn());
    }

    @Test
    void theAllInPlayerWinsWhenTheLastRivalWalksOut() {
        PokerRules rules = new PokerRules();
        PokerState state = rules.start(3, new Random(4));
        state.out[1] = true;
        state.chips[1] = 0;
        state.chips[2] = 0;
        state.allIn[2] = true;
        state.toAct = 0;
        assertEquals(2, rules.leave(state, 0).outcome().winner());
    }
}
