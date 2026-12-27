package dev.glacierlabs.glaciertabletop.runtime.games.battleship;

public record BattleshipView(int[] ownCells, int[] targetCells, int nextShip, boolean ready) {
    public int own(int cell) {
        return ownCells[cell];
    }

    public int target(int cell) {
        return targetCells[cell];
    }
}
