package dev.glacierlabs.glaciertabletop.runtime.games;

public abstract class TurnState implements GameState {
    private final int turn;
    private final Outcome outcome;

    protected TurnState(int turn, Outcome outcome) {
        this.turn = turn;
        this.outcome = outcome;
    }

    @Override
    public final int turn() {
        return outcome.kind() == Outcome.Kind.RUNNING ? turn : -1;
    }

    @Override
    public final Outcome outcome() {
        return outcome;
    }
}
