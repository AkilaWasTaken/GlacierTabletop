package dev.glacierlabs.glaciertabletop.runtime.games.extra;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.memory.MemoryRules;
import dev.glacierlabs.glaciertabletop.runtime.games.memory.MemoryState;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarderGamesTest {
    @Test
    void memoryMatchKeepsTheTurnAndMissPasses() {
        MemoryRules rules = new MemoryRules();
        MemoryState state = rules.start(2, new Random(5));
        int a = 0;
        int pair = -1;
        int other = -1;
        for (int card = 1; card < state.cards(); card++) {
            if (state.value(card) == state.value(a)) {
                pair = card;
            } else if (other < 0) {
                other = card;
            }
        }
        MemoryState miss = rules.apply(rules.apply(state, 0, Move.at(a)), 0, Move.at(other));
        assertEquals(1, miss.turn());
        assertTrue(miss.peeking(a));
        MemoryState hit = rules.apply(rules.apply(state, 0, Move.at(a)), 0, Move.at(pair));
        assertEquals(0, hit.turn());
        assertEquals(1, hit.score(0));
        assertFalse(rules.legalMoves(hit, 0).contains(Move.at(pair)));
    }
}
