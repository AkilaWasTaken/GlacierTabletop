package dev.glacierlabs.glaciertabletop.api;

import dev.glacierlabs.glaciertabletop.api.model.GameInfo;
import dev.glacierlabs.glaciertabletop.api.model.PlayerStats;
import dev.glacierlabs.glaciertabletop.api.model.RankedPlayer;
import dev.glacierlabs.glaciertabletop.api.model.TableInfo;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Games, open tables and player records.
 *
 * <p>Obtain it from {@link GlacierTabletopApi#getTabletopApi()}. Every method
 * must be called on the Bukkit primary thread, and every method except
 * {@link #isAvailable()} throws {@link dev.glacierlabs.glaciertabletop.api.exception.FeatureUnavailableException} while the
 * {@code tables} module is off.</p>
 *
 * @since 1.0.0
 */
public interface TabletopApi extends FeatureApi {

    /**
     * Lists the games that are switched on, in menu order.
     *
     * @return an unmodifiable list of games
     */
    List<GameInfo> getGames();

    /**
     * Lists the tables waiting for players, oldest first.
     *
     * @return an unmodifiable list of open tables
     */
    List<TableInfo> getOpenTables();

    /**
     * Returns the game a player is playing. Spectators don't count.
     *
     * @param player player to look up
     * @return the game id, or an empty optional if the player isn't in a running match
     */
    Optional<String> getCurrentGame(UUID player);

    /**
     * Opens the games screen for a player.
     *
     * @param player player to open it for
     * @return {@code false} if the player is in a match or was just in a fight
     */
    boolean openMenu(Player player);

    /**
     * Opens one game's lobby for a player.
     *
     * @param player player to open it for
     * @param gameId id of the game, see {@link ModuleIds}
     * @return {@code false} if the game is off, the player may not play it, or
     *         the player is in a match or was just in a fight
     */
    boolean openGame(Player player, String gameId);

    /**
     * Returns a player's record in one game.
     *
     * @param player player to look up
     * @param gameId id of the game, see {@link ModuleIds}
     * @return the record, or an empty optional if the player has none or the
     *         {@code stats} module is off
     */
    Optional<PlayerStats> getStats(UUID player, String gameId);

    /**
     * Returns the best rated players of one game, best first.
     *
     * @param gameId id of the game, see {@link ModuleIds}
     * @param limit most players to return, up to 100
     * @return an unmodifiable list, empty while the {@code stats} module is off
     */
    List<RankedPlayer> getTopPlayers(String gameId, int limit);
}
