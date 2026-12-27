package dev.glacierlabs.glaciertabletop.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Published once when a match ends, after its stakes are settled or returned.
 *
 * <p>The event is synchronous and cannot be cancelled. On Folia it is called on the global region thread.</p>
 *
 * @since 1.0.0
 */
public final class GlacierTabletopMatchEndEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final String gameId;
    private final List<UUID> players;
    private final UUID winner;
    private final String reason;
    private final long pot;
    private final boolean voided;

    /**
     * Creates the event.
     *
     * @param gameId id of the game, one of {@link dev.glacierlabs.glaciertabletop.api.ModuleIds}' game ids
     * @param players players by seat, first mover first
     * @param winner the winner, or {@code null} for a draw or a voided match
     * @param reason why the match ended, for example {@code checkmate}, {@code resign} or {@code timeout}
     * @param pot the total staked, before any server fee; {@code 0} for a free table
     * @param voided {@code true} if the match was called off and every stake was returned
     * @throws NullPointerException if {@code gameId}, {@code players} or {@code reason} is {@code null}
     */
    public GlacierTabletopMatchEndEvent(String gameId, List<UUID> players, UUID winner, String reason, long pot,
                                        boolean voided) {
        this.gameId = Objects.requireNonNull(gameId, "gameId");
        this.players = List.copyOf(Objects.requireNonNull(players, "players"));
        this.winner = winner;
        this.reason = Objects.requireNonNull(reason, "reason");
        this.pot = pot;
        this.voided = voided;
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
     * Returns the winner.
     *
     * @return the winner's id, or {@code null} for a draw or a voided match
     */
    public UUID getWinner() {
        return winner;
    }

    /**
     * Returns whether the match ended level.
     *
     * @return {@code true} for a draw that was not voided
     */
    public boolean isDraw() {
        return winner == null && !voided;
    }

    /**
     * Returns why the match ended.
     *
     * @return reason key
     */
    public String getReason() {
        return reason;
    }

    /**
     * Returns the total staked.
     *
     * @return pot before fees
     */
    public long getPot() {
        return pot;
    }

    /**
     * Returns whether the match was called off.
     *
     * @return {@code true} if every stake was returned and no result counts
     */
    public boolean isVoided() {
        return voided;
    }

    /**
     * {@inheritDoc}
     *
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
