package dev.glacierlabs.glaciertabletop.api.model;

/**
 * One line of a leaderboard.
 *
 * @param name last known player name
 * @param rating current rating
 * @param wins matches won
 * @since 1.0.0
 */
public record RankedPlayer(String name, int rating, int wins) {
}
