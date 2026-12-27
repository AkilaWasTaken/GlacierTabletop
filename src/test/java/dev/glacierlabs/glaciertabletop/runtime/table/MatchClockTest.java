package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import dev.glacierlabs.glaciertabletop.runtime.games.battleship.BattleshipRules;
import dev.glacierlabs.glaciertabletop.runtime.games.tictactoe.TicTacToeRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchClockTest {
    private final MatchLifecycleTest.FakeHost host = new MatchLifecycleTest.FakeHost();

    private Match match(int turn, int total) {
        return new Match("c", "tictactoe", new TicTacToeRules(), java.util.List.of(
                new Participant(MatchLifecycleTest.ALICE, "Alice"), new Participant(MatchLifecycleTest.BOB, "Bob")),
                0, new MatchSettings(turn, total, true), host, new java.util.Random(1));
    }

    @Test
    void turnClockCountsDown() {
        Match match = match(10, 0);
        match.tick();
        match.tick();
        assertEquals(8, match.secondsLeft(0));
        assertEquals(10, match.secondsLeft(1));
    }

    @Test
    void totalTimeRunsOnlyOnOwnTurn() {
        Match match = match(60, 20);
        for (int i = 0; i < 5; i++) {
            match.tick();
        }
        match.click(MatchLifecycleTest.ALICE, 0);
        for (int i = 0; i < 3; i++) {
            match.tick();
        }
        assertEquals(15, match.totalLeft(0));
        assertEquals(17, match.totalLeft(1));
    }

    @Test
    void totalTimeOutLoses() {
        Match match = match(60, 4);
        for (int i = 0; i < 4; i++) {
            match.tick();
        }
        assertEquals(1, host.results.size());
        assertEquals(Outcome.Kind.WIN, host.results.get(0).outcome().kind());
        assertEquals(1, host.results.get(0).outcome().winner());
        assertEquals("time", host.results.get(0).reason());
    }

    @Test
    void missingThePlacingTimeDoesNotFireAShot() {
        Match match = new Match("b", "battleship", new BattleshipRules(), java.util.List.of(
                new Participant(MatchLifecycleTest.ALICE, "Alice"), new Participant(MatchLifecycleTest.BOB, "Bob")),
                0, new MatchSettings(5, 0, true), host, new java.util.Random(1));
        match.click(MatchLifecycleTest.BOB, BattleshipRules.SCATTER_CELL);
        match.click(MatchLifecycleTest.BOB, BattleshipRules.READY_CELL);
        for (int i = 0; i < 15; i++) {
            match.tick();
        }
        assertEquals(BattleshipRules.READY, match.lastMove().kind());
        assertEquals(5, match.secondsLeft(0));
    }
}
