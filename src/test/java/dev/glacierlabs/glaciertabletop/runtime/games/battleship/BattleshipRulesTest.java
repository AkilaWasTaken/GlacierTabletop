package dev.glacierlabs.glaciertabletop.runtime.games.battleship;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleshipRulesTest {
    private final BattleshipRules rules = new BattleshipRules();

    private BattleshipState fleetsReady() {
        BattleshipState state = rules.start(2, new Random(1));
        for (int seat = 0; seat < 2; seat++) {
            for (int row = 0; row < BattleshipRules.FLEET.length; row++) {
                state = rules.apply(state, seat, BattleshipRules.place(row * 10, false));
            }
            state = rules.apply(state, seat, BattleshipRules.ready());
        }
        return state;
    }

    @Test
    void placingIsSimultaneous() {
        BattleshipState state = rules.start(2, new Random(1));
        assertEquals(-1, state.turn());
        assertFalse(rules.legalMoves(state, 0).isEmpty());
        assertFalse(rules.legalMoves(state, 1).isEmpty());
    }

    @Test
    void overlappingShipIllegal() {
        BattleshipState state = rules.apply(rules.start(2, new Random(1)), 0, BattleshipRules.place(0, false));
        BattleshipState placed = state;
        assertThrows(IllegalArgumentException.class, () -> rules.apply(placed, 0, BattleshipRules.place(2, true)));
    }

    @Test
    void outOfBoundsIllegal() {
        BattleshipState state = rules.start(2, new Random(1));
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, 0, BattleshipRules.place(7, false)));
        BattleshipState down = rules.apply(state, 0, BattleshipRules.rotate());
        assertThrows(IllegalArgumentException.class, () -> rules.apply(down, 0, BattleshipRules.place(70, true)));
    }

    @Test
    void rotateChangesOrientation() {
        BattleshipState state = rules.start(2, new Random(1));
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, 0, BattleshipRules.place(0, true)));
        BattleshipState down = rules.apply(state, 0, BattleshipRules.rotate());
        assertTrue(down.down(0));
        assertFalse(down.down(1));
        BattleshipState placed = rules.apply(down, 0, BattleshipRules.place(0, true));
        assertEquals(BattleshipState.SHIP, placed.view(0).own(40));
    }

    @Test
    void readyOnlyWhenFleetPlaced() {
        BattleshipState state = rules.start(2, new Random(1));
        assertThrows(IllegalArgumentException.class, () -> rules.apply(state, 0, BattleshipRules.ready()));
    }

    @Test
    void firingStartsWithSeatZero() {
        BattleshipState state = fleetsReady();
        assertEquals(0, state.turn());
        assertTrue(state.firing());
    }

    @Test
    void hitFiresAgain() {
        BattleshipState state = rules.apply(fleetsReady(), 0, BattleshipRules.fire(0));
        assertEquals(0, state.turn());
        assertEquals(BattleshipState.HIT, state.view(0).target(0));
    }

    @Test
    void missPassesTurn() {
        BattleshipState state = rules.apply(fleetsReady(), 0, BattleshipRules.fire(99));
        assertEquals(1, state.turn());
        assertEquals(BattleshipState.MISS, state.view(1).own(99));
    }

    @Test
    void sinkingAllWins() {
        BattleshipState state = fleetsReady();
        for (int row = 0; row < BattleshipRules.FLEET.length; row++) {
            for (int column = 0; column < BattleshipRules.FLEET[row]; column++) {
                state = rules.apply(state, 0, BattleshipRules.fire(row * 10 + column));
            }
        }
        assertEquals(Outcome.Kind.WIN, state.outcome().kind());
        assertEquals(0, state.outcome().winner());
    }

    @Test
    void viewHidesRivalShips() {
        BattleshipState state = rules.apply(fleetsReady(), 0, BattleshipRules.fire(0));
        BattleshipView view = state.view(0);
        for (int cell = 0; cell < 100; cell++) {
            assertFalse(view.target(cell) == BattleshipState.SHIP, "rival ship shown at " + cell);
        }
        assertEquals(BattleshipState.SHIP, view.own(1));
    }

    @Test
    void sunkShipIsRevealed() {
        BattleshipState state = fleetsReady();
        state = rules.apply(state, 0, BattleshipRules.fire(40));
        state = rules.apply(state, 0, BattleshipRules.fire(41));
        assertEquals(BattleshipState.SUNK, state.view(0).target(40));
        assertEquals(BattleshipState.SUNK, state.view(0).target(41));
    }

    @Test
    void autoPlaceIsLegal() {
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            BattleshipState state = rules.start(2, random);
            int guard = 0;
            while (!state.ready(0) && guard++ < 60) {
                Move move = rules.autoMove(state, 0, random);
                state = rules.apply(state, 0, move);
            }
            assertTrue(state.ready(0), "seed " + seed);
            int ships = 0;
            for (int cell = 0; cell < 100; cell++) {
                ships += state.view(0).own(cell) == BattleshipState.SHIP ? 1 : 0;
            }
            assertEquals(17, ships);
        }
    }

    @Test
    void autoFireFollowsAHit() {
        BattleshipState state = rules.apply(fleetsReady(), 0, BattleshipRules.fire(22));
        Move move = rules.autoMove(state, 0, new Random(9));
        assertTrue(move.to() == 21 || move.to() == 23 || move.to() == 12 || move.to() == 32, move::toString);
    }

    @Test
    void randomFleetIsCompleteAndFits() {
        int cells = Arrays.stream(BattleshipRules.FLEET).sum();
        for (int seed = 0; seed < 200; seed++) {
            BattleshipState state = rules.apply(rules.start(2, new Random(seed)), 0, BattleshipRules.scatter());
            int[] sea = state.sea(0, true);
            assertEquals(cells, Arrays.stream(sea).filter(cell -> cell == BattleshipState.SHIP).count());
            assertEquals(0, state.view(0).nextShip());
            assertTrue(rules.legalMoves(state, 0).contains(BattleshipRules.ready()));
        }
    }

    @Test
    void anotherRandomFleetIsDifferent() {
        BattleshipState first = rules.apply(rules.start(2, new Random(3)), 0, BattleshipRules.scatter());
        BattleshipState second = rules.apply(first, 0, BattleshipRules.scatter());
        assertFalse(Arrays.equals(first.sea(0, true), second.sea(0, true)));
    }

    @Test
    void shipsStayHiddenFromTheOtherSide() {
        BattleshipState state = fleetsReady();
        for (int cell : state.sea(1, false)) {
            assertFalse(cell == BattleshipState.SHIP);
        }
    }
}
