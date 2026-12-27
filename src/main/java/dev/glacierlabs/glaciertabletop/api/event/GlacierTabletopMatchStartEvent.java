package dev.glacierlabs.glaciertabletop.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Published when a match starts, after its stakes are taken.
 *
 * <p>The event is synchronous and cannot be cancelled. On Folia it is called on the global region thread.</p>
 *
 * @since 1.0.0
 */
public final class GlacierTabletopMatchStartEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String gameId;
    private final List<UUID> players;
    private final long stake;

    /**
     * Creates the event.
     *
     * @param gameId id of the game, one of {@link dev.glacierlabs.glaciertabletop.api.ModuleIds}' game ids
     * @param players players by seat, first mover first
     * @param stake amount each player put in; {@code 0} for a free table
     * @throws NullPointerException if {@code gameId} or {@code players} is {@code null}
     */
    public GlacierTabletopMatchStartEvent(String gameId, List<UUID> players, long stake) {
        this.gameId = Objects.requireNonNull(gameId, "gameId");
        this.players = List.copyOf(Objects.requireNonNull(players, "players"));
        this.stake = stake;
    }

    /**
     * Returns the game id.
     *
     * @return game id
     */
    public String getGameId() {
        return gameId;
    }

    /**
     * Returns the players by seat.
     *
     * @return unmodifiable list of player ids
     */
    public List<UUID> getPlayers() {
        return players;
    }

    /**
     * Returns what each player put in.
     *
     * @return stake per player, {@code 0} for a free table
     */
    public long getStake() {
        return stake;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Returns this event type's Bukkit handler list.
     *
     * @return the handler list
     */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
