package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import dev.glacierlabs.glaciertabletop.runtime.games.battleship.BattleshipRules;
import dev.glacierlabs.glaciertabletop.runtime.games.checkers.CheckersRules;
import dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessRules;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigRules;
import dev.glacierlabs.glaciertabletop.runtime.games.rps.RpsRules;
import dev.glacierlabs.glaciertabletop.runtime.games.tictactoe.TicTacToeRules;
import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MatchLifecycleTest {
    static final UUID ALICE = UUID.randomUUID();
    static final UUID BOB = UUID.randomUUID();

    static final class FakeHost implements MatchHost {
        final List<MatchResultData> results = new ArrayList<>();
        int renders;
        long clock = 1000;

        @Override
        public void render() {
            renders++;
        }

        @Override
        public void sound(UUID player, Cue cue) {
        }

        @Override
        public void finished(MatchResultData result) {
            results.add(result);
        }

        @Override
        public long now() {
            return clock;
        }
    }

    final FakeHost host = new FakeHost();

    Match match(GameRules<?> rules, MatchSettings settings) {
        return new Match("m1", rules.id(), rules, List.of(new Participant(ALICE, "Alice"), new Participant(BOB, "Bob")),
                100, settings, host, new Random(5));
    }

    Match tictactoe() {
        return match(new TicTacToeRules(), new MatchSettings(30, 0, true));
    }

    @Test
    void legalMovesAreWorkedOutOncePerPosition() {
        int[] asked = {0};
        TicTacToeRules rules = new TicTacToeRules();
        Match match = match((GameRules<?>) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{GameRules.class},
                (proxy, method, arguments) -> {
                    if (method.getName().equals("legalMoves")) {
                        asked[0]++;
                    }
                    return method.invoke(rules, arguments);
                }), new MatchSettings(30, 0, true));
        int before = asked[0];
        for (int i = 0; i < 20; i++) {
            match.legal(0);
            match.hints(0);
            match.sources(1);
        }
        assertEquals(before, asked[0]);
        assertEquals(9, match.legal(0).size());
        assertTrue(match.click(ALICE, 4));
        assertEquals(8, match.legal(1).size());
        assertTrue(match.legal(0).isEmpty());
    }

    @Test
    void outOfTurnClickIgnored() {
        Match match = tictactoe();
        assertFalse(match.click(BOB, 0));
        assertEquals(-1, ((LineState) match.state()).at(0));
    }

    @Test
    void clickPlaysAMove() {
        Match match = tictactoe();
        assertTrue(match.click(ALICE, 4));
        assertEquals(0, ((LineState) match.state()).at(4));
        assertEquals(1, match.state().turn());
    }

    @Test
    void doubleClickAppliesOnce() {
        Match match = match(new CheckersRules(), new MatchSettings(30, 0, true));
        match.click(ALICE, 42);
        match.click(ALICE, 42);
        assertEquals(42, match.selected(0));
        host.clock += 1000;
        match.click(ALICE, 42);
        assertEquals(-1, match.selected(0));
    }

    @Test
    void selectThenMove() {
        Match match = match(new CheckersRules(), new MatchSettings(30, 0, true));
        assertTrue(match.click(ALICE, 42));
        assertEquals(42, match.selected(0));
        assertEquals(java.util.Set.of(33, 35), match.hints(0));
        assertTrue(match.click(ALICE, 33));
        assertEquals(-1, match.selected(0));
        assertEquals(1, match.state().turn());
    }

    @Test
    void sourcesShowWhatCanMove() {
        Match match = match(new CheckersRules(), new MatchSettings(30, 0, true));
        assertEquals(java.util.Set.of(40, 42, 44, 46), match.sources(0));
        assertTrue(match.sources(1).isEmpty());
    }

    @Test
    void promotionAsksChoice() {
        Match match = new Match("m2", "chess", new ChessRules(), List.of(new Participant(ALICE, "Alice"),
                new Participant(BOB, "Bob")), 0, new MatchSettings(30, 0, true), host, new Random(1),
                ChessRules.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1"));
        match.click(ALICE, 8);
        match.click(ALICE, 0);
        assertEquals(4, match.choices(0).size());
        int knight = 0;
        for (int i = 0; i < 4; i++) {
            if (match.choices(0).get(i).extra() == 'n') {
                knight = i;
            }
        }
        assertTrue(match.choose(ALICE, knight));
        assertEquals('N', ((dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessState) match.state()).at(0));
    }

    @Test
    void timeoutPlaysMoveThenLoses() {
        Match match = match(new TicTacToeRules(), new MatchSettings(3, 0, true));
        for (int i = 0; i < 3; i++) {
            match.tick();
        }
        assertEquals(1, match.state().turn());
        assertTrue(match.timedOut(0));
        LineState afterAuto = (LineState) match.state();
        int free = 0;
        while (afterAuto.at(free) >= 0) {
            free++;
        }
        match.click(BOB, free);
        for (int i = 0; i < 3; i++) {
            match.tick();
        }
        assertEquals(1, host.results.size());
        assertEquals(Outcome.Kind.WIN, host.results.get(0).outcome().kind());
        assertEquals(1, host.results.get(0).outcome().winner());
        assertEquals("timeout", host.results.get(0).reason());
    }

    @Test
    void realMoveClearsTheStrike() {
        Match match = match(new TicTacToeRules(), new MatchSettings(3, 0, true));
        for (int i = 0; i < 3; i++) {
            match.tick();
        }
        LineState before = (LineState) match.state();
        int open = 0;
        while (before.at(open) >= 0) {
            open++;
        }
        match.click(BOB, open);
        host.clock += 1000;
        LineState state = (LineState) match.state();
        int free = 0;
        while (state.at(free) >= 0) {
            free++;
        }
        match.click(ALICE, free);
        assertFalse(match.timedOut(0));
    }

    @Test
    void quitGivesWinToOpponent() {
        Match match = tictactoe();
        match.quit(ALICE);
        assertEquals(1, host.results.get(0).outcome().winner());
        assertEquals("quit", host.results.get(0).reason());
        assertTrue(match.finished());
    }

    @Test
    void shutdownVoidsAndRefunds() {
        Match match = tictactoe();
        match.voidMatch();
        MatchResultData result = host.results.get(0);
        assertEquals(Outcome.Kind.DRAW, result.outcome().kind());
        assertEquals("void", result.reason());
        assertTrue(result.voided());
    }

    @Test
    void resignGivesWin() {
        Match match = tictactoe();
        match.resign(BOB);
        assertEquals(0, host.results.get(0).outcome().winner());
        assertEquals("resign", host.results.get(0).reason());
    }

    @Test
    void drawOfferAcceptedEnds() {
        Match match = tictactoe();
        assertTrue(match.offerDraw(ALICE));
        assertEquals(0, match.drawOfferedBy());
        assertFalse(match.offerDraw(ALICE));
        assertTrue(match.offerDraw(BOB));
        assertEquals(Outcome.Kind.DRAW, host.results.get(0).outcome().kind());
        assertEquals("agreed", host.results.get(0).reason());
    }

    @Test
    void drawOfferExpiresOnMove() {
        Match match = tictactoe();
        match.offerDraw(ALICE);
        match.click(ALICE, 0);
        assertEquals(-1, match.drawOfferedBy());
    }

    @Test
    void gameEndFinishesOnce() {
        Match match = tictactoe();
        int[] cells = {0, 3, 1, 4, 2};
        for (int cell : cells) {
            host.clock += 1000;
            match.click(match.state().turn() == 0 ? ALICE : BOB, cell);
        }
        assertEquals(1, host.results.size());
        assertEquals("line", host.results.get(0).reason());
        match.quit(BOB);
        assertEquals(1, host.results.size());
        assertEquals(200, host.results.get(0).pot());
    }

    @Test
    void spectatorsCanComeAndGo() {
        Match match = tictactoe();
        UUID watcher = UUID.randomUUID();
        match.addSpectator(watcher);
        assertTrue(match.spectators().contains(watcher));
        match.quit(watcher);
        assertFalse(match.spectators().contains(watcher));
        assertFalse(match.finished());
    }

    @Test
    void twoIdlePlayersDraw() {
        Match match = match(new RpsRules(3), new MatchSettings(5, 0, true));
        for (int second = 0; second < 60 && !match.finished(); second++) {
            match.tick();
        }
        assertTrue(match.finished());
        assertEquals(Outcome.Kind.DRAW, match.outcome().kind());
        assertEquals("timeout", match.outcome().reason());
    }

    @Test
    void arrangingAFleetDoesNotRewindTheClock() {
        Match match = match(new BattleshipRules(), new MatchSettings(30, 0, true));
        int full = match.secondsLeft(0);
        assertEquals(90, full);
        for (int second = 0; second < 10; second++) {
            match.tick();
        }
        match.click(ALICE, BattleshipRules.SCATTER_CELL);
        assertEquals(80, match.secondsLeft(0));
    }

    @Test
    void someoneElseLeavingKeepsYourClock() {
        List<Participant> seats = List.of(new Participant(ALICE, "Alice"), new Participant(BOB, "Bob"),
                new Participant(UUID.randomUUID(), "Cleo"));
        Match match = new Match("m", "pig", new PigRules(50, 6), seats, 0, new MatchSettings(30, 0, false), host, new Random(1));
        for (int second = 0; second < 7; second++) {
            match.tick();
        }
        match.quit(seats.get(2).id());
        assertFalse(match.finished());
        assertTrue(match.out(2));
        assertEquals(23, match.secondsLeft(0));
    }

    static final UUID CLEO = UUID.randomUUID();

    Match three(int turnSeconds) {
        return new Match("m", "pig", new PigRules(50, 6), List.of(new Participant(ALICE, "Alice"),
                new Participant(BOB, "Bob"), new Participant(CLEO, "Cleo")), 100, new MatchSettings(turnSeconds, 0, true),
                host, new Random(1));
    }

    @Test
    void aDrawNeedsEveryoneStillPlaying() {
        Match match = three(30);
        assertTrue(match.offerDraw(ALICE));
        assertTrue(match.offerDraw(BOB));
        assertFalse(match.finished());
        assertFalse(match.offerDraw(BOB));
        assertTrue(match.offerDraw(CLEO));
        assertEquals("agreed", match.outcome().reason());
    }

    @Test
    void aPlayerWhoLeftHasNoSayInADraw() {
        Match match = three(30);
        match.resign(CLEO);
        assertFalse(match.offerDraw(CLEO));
        assertTrue(match.offerDraw(ALICE));
        assertTrue(match.offerDraw(BOB));
        assertTrue(match.finished());
    }

    @Test
    void theNextPlayerGetsTheirWholeTurn() {
        Match match = match(new TicTacToeRules(), new MatchSettings(3, 0, true));
        for (int second = 0; second < 3; second++) {
            match.tick();
        }
        assertEquals(1, match.state().turn());
        assertEquals(3, match.secondsLeft(1));
    }
}
