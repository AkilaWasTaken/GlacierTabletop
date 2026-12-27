package dev.glacierlabs.glaciertabletop.api.model;

import java.util.List;
import java.util.UUID;

/**
 * A table waiting for players, as it was when this snapshot was taken.
 *
 * @param id table id
 * @param gameId game id, see {@link dev.glacierlabs.glaciertabletop.api.ModuleIds}
 * @param host player who opened the table
 * @param seated everyone seated, host included
 * @param capacity number of seats
 * @param stake amount each player puts in, {@code 0} for a free table
 * @since 1.0.0
 */
public record TableInfo(String id, String gameId, UUID host, List<UUID> seated, int capacity, long stake) {

    /**
     * Copies the list of seated players.
     */
    public TableInfo {
        seated = List.copyOf(seated);
    }
}
