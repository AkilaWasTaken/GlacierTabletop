package dev.glacierlabs.glaciertabletop.api.model;

/**
 * A player's record in one game.
 *
 * @param wins matches won
 * @param losses matches lost
 * @param draws matches drawn
 * @param rating current rating
 * @param bestStreak longest run of wins
 * @since 1.0.0
 */
public record PlayerStats(int wins, int losses, int draws, int rating, int bestStreak) {
}
