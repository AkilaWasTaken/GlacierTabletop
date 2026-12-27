package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SampleTest {
    @Test
    void everyGamePlaysItselfInTheMenu() {
        for (GameModule module : GameScreens.GAMES) {
            GameScreens game = new GameScreens(module, 4, 1);
            Demo demo = new Demo(module.getId(), game.match.rules(), () -> game.view);
            Sample first = demo.at(Demo.STEP_MILLIS);
            assertSame(first, demo.at(Demo.STEP_MILLIS + 1), module.getId() + " moves too early");
            boolean moved = false;
            boolean ended = false;
            boolean again = false;
            for (int step = 2; step < 1500 && !again; step++) {
                Sample now = demo.at(step * Demo.STEP_MILLIS);
                moved |= !now.sprites().equals(first.sprites());
                again = ended && !demo.finished();
                ended |= demo.finished();
                if (step > 40) {
                    continue;
                }
                List<Sprite> drawn = new ArrayList<>();
                now.draw(drawn, 1.21, 1.21, 1.9, 1.9);
                assertTrue(drawn.size() > 4 && drawn.size() < 340, module.getId() + " draws " + drawn.size());
                assertEquals(drawn.size(), drawn.stream().map(Sprite::key).distinct().count(), module.getId() + " repeats a key");
                for (Sprite sprite : drawn) {
                    assertTrue(sprite.x() > 0.2 && sprite.x() < 2.22 && sprite.y() > 0.2 && sprite.y() < 2.22, module.getId() + " spills: " + sprite);
                }
                GameScreensTest.check(module.getId(), new Chrome.Frame(drawn, List.of()));
            }
            assertTrue(moved && again, module.getId() + " moved " + moved + ", started over " + again);
            assertTrue(game.missing.isEmpty(), () -> "missing " + game.missing);
        }
    }
}
