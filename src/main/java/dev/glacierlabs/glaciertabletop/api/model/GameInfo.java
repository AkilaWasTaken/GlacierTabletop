package dev.glacierlabs.glaciertabletop.api.model;

/**
 * One game a server offers.
 *
 * @param id game id, see {@link dev.glacierlabs.glaciertabletop.api.ModuleIds}
 * @param name name shown to players
 * @param minPlayers fewest players a match needs
 * @param maxPlayers most players at one table
 * @since 1.0.0
 */
public record GameInfo(String id, String name, int minPlayers, int maxPlayers) {
}
