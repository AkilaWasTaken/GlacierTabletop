package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameState;
import dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Execution(ExecutionMode.CONCURRENT)
class GameScreensTest {
    private static final double SLACK = 0.02;

    static Stream<String> games() {
        return GameScreens.GAMES.stream().map(GameModule::getId);
    }

    private static GameModule game(String id) {
        return GameScreens.GAMES.stream().filter(module -> module.getId().equals(id)).findFirst().orElseThrow();
    }

    static void check(String where, Chrome.Frame frame) {
        Set<String> keys = new HashSet<>();
        for (Sprite sprite : frame.sprites()) {
            assertTrue(keys.add(sprite.key()), () -> where + " draws " + sprite.key() + " twice");
            boolean text = sprite.kind() == Sprite.Kind.TEXT || sprite.kind() == Sprite.Kind.GLYPH;
            double half = switch (sprite.kind()) {
                case TEXT -> Glyphs.width(sprite.text(), sprite.scale()) / 2;
                default -> sprite.width() / 2;
            };
            assertTrue(sprite.x() - half >= -SLACK && sprite.x() + half <= Theme.WIDTH + SLACK
                    && sprite.y() - sprite.height() / 2 >= -SLACK && sprite.y() + sprite.height() / 2 <= Theme.HEIGHT + SLACK,
                    () -> where + " leaves the screen: " + sprite);
            assertTrue(!text || !sprite.text().contains("{"), () -> where + " shows a raw token: " + sprite.text());
        }
        Set<Integer> ids = new HashSet<>();
        for (Hotspot spot : frame.hotspots()) {
            assertTrue(ids.add(spot.id()), () -> where + " has two hotspots with id " + spot.id());
            assertTrue(spot.x() >= -SLACK && spot.y() >= -SLACK && spot.x() + spot.width() <= Theme.WIDTH + SLACK
                    && spot.y() + spot.height() <= Theme.HEIGHT + SLACK, () -> where + " has a hotspot off screen: " + spot);
        }
    }

    @ParameterizedTest
    @MethodSource("games")
    void everyMoveCanBeClickedAndEveryFrameIsSound(String id) {
        Random random = new Random(11);
        for (int round = 0; round < 6; round++) {
            GameScreens game = new GameScreens(game(id), 2 + round, 100 + round);
            for (int move = 0; move < 400; move++) {
                for (int viewer = -1; viewer < game.match.seats().size(); viewer++) {
                    List<Hotspot> spots = game.frame(viewer, ViewContext.NO_HOVER).hotspots();
                    int hover = spots.isEmpty() ? ViewContext.NO_HOVER : spots.get(random.nextInt(spots.size())).id();
                    check(id + " move " + move + " seat " + viewer, game.frame(viewer, hover));
                }
                GameState before = game.match.state();
                if (!game.clickRandomMove()) {
                    break;
                }
                assertNotSame(before, game.match.state(), () -> id + " ignored a legal move");
            }
            assertEquals(Set.of(), game.missing, "missing language keys");
        }
    }

    @Test
    void theNewestChessMoveIsAlwaysListed() {
        GameScreens game = new GameScreens(game("chess"), 2, 5);
        for (int move = 0; move < 40 && !game.match.finished(); move++) {
            game.clickRandomMove();
            if (game.match.finished()) {
                return;
            }
            List<String> history = ((ChessState) game.match.state()).history();
            String newest = history.get(history.size() - 1);
            assertTrue(game.frame(0, ViewContext.NO_HOVER).sprites().stream()
                    .anyMatch(sprite -> sprite.key().startsWith("side-") && sprite.text().contains(newest)), newest);
        }
    }
}
