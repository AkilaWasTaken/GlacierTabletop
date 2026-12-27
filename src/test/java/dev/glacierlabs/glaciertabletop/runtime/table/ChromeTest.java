package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChromeTest {
    private static final Chrome.Result WIN = new Chrome.Result("You win", "Checkmate", true,
            List.of("+190"), true);

    private static Chrome.Model model(int hover, int left, Chrome.Result result, List<String> choices, int players) {
        List<Chrome.Player> seats = new ArrayList<>();
        for (int seat = 0; seat < players; seat++) {
            seats.add(new Chrome.Player("Player" + seat, Theme.WHITE, null, "note", "", seat == 0, false));
        }
        return new Chrome.Model("Chess", Palette.CHESS, players > 2 ? Chrome.WIDE_SPLIT : Chrome.SQUARE_SPLIT, "$200.00", seats, true, left, 20, "Your move", false,
                List.of("1. e4 e5"), List.of(new Chrome.Button(Hotspot.RULES, "Rules", true, false),
                new Chrome.Button(Hotspot.DRAW, "Offer draw", true, false), new Chrome.Button(Hotspot.RESIGN, "Resign", true, false)),
                choices, hover, result, null);
    }

    private static Chrome.Model model(int hover, int left, Chrome.Result result) {
        return model(hover, left, result, List.of(), 2);
    }

    private static Sprite sprite(Chrome.Frame frame, String key) {
        return frame.sprites().stream().filter(sprite -> sprite.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void buttonsHaveHotspots() {
        Set<Integer> ids = Set.copyOf(Chrome.build(model(Integer.MIN_VALUE, 20, null)).hotspots().stream()
                .map(Hotspot::id).toList());
        assertTrue(ids.containsAll(Set.of(Hotspot.RULES, Hotspot.DRAW, Hotspot.RESIGN)));
    }

    @Test
    void hoverLightsUpTheButton() {
        Chrome.Frame plain = Chrome.build(model(Integer.MIN_VALUE, 20, null));
        Chrome.Frame hovered = Chrome.build(model(Hotspot.DRAW, 20, null));
        String label = "button-label" + Hotspot.DRAW;
        assertTrue(plain.sprites().stream().noneMatch(sprite -> sprite.key().equals("look")));
        assertEquals(sprite(hovered, label).y(), sprite(hovered, "look").y(), 1e-9);
        assertNotEquals(sprite(plain, label).text(), sprite(hovered, label).text());
    }

    @Test
    void clockEmptiesAsTimeRuns() {
        double full = sprite(Chrome.build(model(Integer.MIN_VALUE, 20, null)), "clock").width();
        double half = sprite(Chrome.build(model(Integer.MIN_VALUE, 10, null)), "clock").width();
        assertEquals(full / 2, half, 1e-9);
    }

    @Test
    void lastSecondsTurnTheClockRed() {
        assertEquals(Theme.DANGER, sprite(Chrome.build(model(Integer.MIN_VALUE, 4, null)), "clock").color());
        assertNotEquals(Theme.DANGER, sprite(Chrome.build(model(Integer.MIN_VALUE, 6, null)), "clock").color());
    }

    @Test
    void resultShowsReasonAndGains() {
        Chrome.Frame frame = Chrome.build(model(Integer.MIN_VALUE, 20, WIN));
        assertTrue(sprite(frame, "result-title").text().contains("You win"));
        assertTrue(frame.sprites().stream().anyMatch(sprite -> sprite.key().startsWith("confetti")));
        assertTrue(frame.sprites().stream().anyMatch(sprite -> sprite.text().contains("Checkmate")));
        assertTrue(frame.sprites().stream().anyMatch(sprite -> sprite.text().contains("+190")));
        assertTrue(frame.sprites().stream().noneMatch(sprite -> sprite.key().equals("clock")));
    }

    @Test
    void gainsFitNextToSixPlayers() {
        Chrome.Frame frame = Chrome.build(model(Integer.MIN_VALUE, 20, WIN, List.of(), 6));
        assertTrue(frame.sprites().stream().anyMatch(sprite -> sprite.text().contains("+190")));
    }

    @Test
    void choicesBecomeHotspots() {
        List<Integer> ids = Chrome.build(model(Integer.MIN_VALUE, 20, null, List.of("♛", "♜", "♝", "♞"), 2)).hotspots()
                .stream().map(Hotspot::id).toList();
        for (int i = 0; i < 4; i++) {
            assertTrue(ids.contains(Hotspot.CHOICE - i));
        }
    }

    @Test
    void framesAreSound() {
        for (int players = 2; players <= 6; players++) {
            GameScreensTest.check("chrome", Chrome.build(model(Hotspot.DRAW, 3, null, List.of(), players)));
            GameScreensTest.check("chrome result", Chrome.build(model(Hotspot.DRAW, 3, WIN, List.of(), players)));
        }
    }

    @Test
    void squareBoardsFillThePane() {
        BoardFrame frame = BoardFrame.fit(2.0, 2.0);
        Sprite placed = frame.place(Sprite.quad("q", 1, 1, 2, 2, 3, Theme.WHITE));
        assertEquals(Chrome.paneCenter(Chrome.SQUARE_SPLIT), placed.x(), 1e-9);
        assertEquals(Theme.HEIGHT / 2, placed.y(), 1e-9);
        assertEquals(Theme.HEIGHT, placed.height(), 1e-9);
        Hotspot spot = frame.place(new Hotspot(5, 0, 0, 1, 1));
        assertEquals(placed.width() / 2, spot.width(), 1e-9);
    }
}
