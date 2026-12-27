package dev.glacierlabs.glaciertabletop.runtime.games;

public interface GameState {
    int turn();

    Outcome outcome();

    default boolean finished() {
        return outcome().kind() != Outcome.Kind.RUNNING;
    }
}
