package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.tictactoe.TicTacToeRules;
import dev.glacierlabs.glaciertabletop.runtime.games.LineState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComposerTest {
    static final class Grid implements BoardView {
        @Override
        public Palette palette() {
            return Palette.TICTACTOE;
        }

        @Override
        public double width() {
            return 3;
        }

        @Override
        public double height() {
            return 3;
        }

        @Override
        public List<Sprite> sprites(ViewContext context) {
            List<Sprite> sprites = new ArrayList<>();
            LineState state = context.state();
            for (int cell = 0; cell < 9; cell++) {
                sprites.add(Sprite.quad("cell" + cell, cell % 3 + 0.5, cell / 3 + 0.5, 0.9, 0.9, 3, Theme.WHITE));
                if (state.at(cell) >= 0) {
                    sprites.add(Sprite.text("mark" + cell, cell % 3 + 0.5, cell / 3 + 0.5, 5, "x", 2));
                }
            }
            return sprites;
        }

        @Override
        public List<Hotspot> hotspots(ViewContext context) {
            List<Hotspot> spots = new ArrayList<>();
            for (int cell = 0; cell < 9; cell++) {
                spots.add(new Hotspot(cell, cell % 3, cell / 3, 1, 1));
            }
            return spots;
        }

        @Override
        public String status(ViewContext context) {
            return "status";
        }
    }

    private final MatchLifecycleTest.FakeHost host = new MatchLifecycleTest.FakeHost();
    private final Match match = new Match("m", "tictactoe", new TicTacToeRules(), List.of(
            new Participant(MatchLifecycleTest.ALICE, "Alice"), new Participant(MatchLifecycleTest.BOB, "Bob")),
            0, new MatchSettings(30, 0, true), host, new Random(1));

    private Chrome.Frame compose(int viewer, int hover) {
        return Composer.compose(new ViewContext(match, viewer, hover), new Grid(),
                new Composer.Heading("Tic-Tac-Toe", "", List.of()), GameScreens.tables(new TreeSet<>()), Composer.Overlay.NONE, null);
    }

    @Test
    void boardSitsInsideTheBoardArea() {
        Chrome.Frame frame = compose(0, ViewContext.NO_HOVER);
        Sprite cell = frame.sprites().stream().filter(s -> s.key().equals("board:cell4")).findFirst().orElseThrow();
        assertEquals(Chrome.paneCenter(Chrome.SQUARE_SPLIT), cell.x(), 1e-9);
        assertEquals(Theme.HEIGHT / 2, cell.y(), 1e-9);
    }

    @Test
    void cursorOutlinesAClickableCell() {
        Chrome.Frame frame = compose(0, 4);
        assertEquals(4, frame.sprites().stream().filter(s -> s.key().startsWith("cursor-")).count());
    }

    @Test
    void noCursorWhenItIsNotYourTurn() {
        Chrome.Frame frame = compose(1, 4);
        assertTrue(frame.sprites().stream().noneMatch(s -> s.key().startsWith("cursor-")));
    }

    @Test
    void boardHotspotsAreReported() {
        Set<Integer> ids = Set.copyOf(compose(0, ViewContext.NO_HOVER).hotspots().stream().map(Hotspot::id).toList());
        assertTrue(ids.containsAll(Set.of(0, 4, 8, Hotspot.RULES, Hotspot.RESIGN)));
    }

    @Test
    void finishedMatchShowsTheBanner() {
        match.resign(MatchLifecycleTest.BOB);
        Chrome.Frame frame = compose(0, ViewContext.NO_HOVER);
        Sprite title = frame.sprites().stream().filter(s -> s.key().equals("result-title")).findFirst().orElseThrow();
        assertTrue(title.text().contains("You win"));
        assertFalse(frame.hotspots().stream().anyMatch(h -> h.id() == Hotspot.RESIGN));
    }

    @Test
    void spectatorSeesNoButtonsButLeave() {
        Set<Integer> ids = Set.copyOf(compose(-1, ViewContext.NO_HOVER).hotspots().stream().map(Hotspot::id).toList());
        assertFalse(ids.contains(Hotspot.RESIGN));
        assertTrue(ids.contains(Hotspot.LEAVE));
    }

    @Test
    void rulesOverlayReplacesTheSideColumn() {
        Chrome.Frame frame = Composer.compose(new ViewContext(match, 0, ViewContext.NO_HOVER), new Grid(),
                new Composer.Heading("Tic-Tac-Toe", "", List.of()), GameScreens.tables(new TreeSet<>()), new Composer.Overlay(true, false,
                List.of("Three in a row wins"), Composer.Rematch.OPEN, false, List.of()), null);
        assertTrue(frame.sprites().stream().anyMatch(s -> s.text().contains("Three in a row wins")));
    }

    @Test
    void rematchIsOffOnceAPlayerLeft() {
        match.resign(MatchLifecycleTest.BOB);
        Chrome.Frame frame = Composer.compose(new ViewContext(match, 0, ViewContext.NO_HOVER), new Grid(),
                new Composer.Heading("Tic-Tac-Toe", "", List.of()), GameScreens.tables(new TreeSet<>()), new Composer.Overlay(false, false, List.of(),
                Composer.Rematch.GONE, false, List.of()), null);
        assertFalse(frame.hotspots().stream().anyMatch(spot -> spot.id() == Hotspot.REMATCH));
        assertTrue(frame.sprites().stream().anyMatch(sprite -> sprite.text().contains("No rematch")));
    }
}
