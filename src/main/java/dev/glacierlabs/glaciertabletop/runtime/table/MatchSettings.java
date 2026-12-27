package dev.glacierlabs.glaciertabletop.runtime.table;

public record MatchSettings(int turnSeconds, int totalSeconds, boolean drawOffers) {
    public MatchSettings {
        turnSeconds = Math.max(3, turnSeconds);
        totalSeconds = Math.max(0, totalSeconds);
    }
}
