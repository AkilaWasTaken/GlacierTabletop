package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.UUID;

public interface MatchHost {
    enum Cue {
        SELECT, MOVE, OFFER
    }

    void render();

    void sound(UUID player, Cue cue);

    void finished(MatchResultData result);

    long now();
}
