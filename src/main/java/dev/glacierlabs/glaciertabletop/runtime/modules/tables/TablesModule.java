package dev.glacierlabs.glaciertabletop.runtime.modules.tables;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.api.TabletopApi;
import dev.glacierlabs.glaciertabletop.api.exception.FeatureUnavailableException;
import dev.glacierlabs.glaciertabletop.api.model.GameInfo;
import dev.glacierlabs.glaciertabletop.api.model.PlayerStats;
import dev.glacierlabs.glaciertabletop.api.model.RankedPlayer;
import dev.glacierlabs.glaciertabletop.api.model.TableInfo;
import dev.glacierlabs.glaciertabletop.runtime.bridge.MainThreadGuard;
import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleContext;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;
import dev.glacierlabs.glaciertabletop.runtime.table.GameDefinition;
import dev.glacierlabs.glaciertabletop.runtime.table.GameRegistry;
import dev.glacierlabs.glaciertabletop.runtime.table.LangText;
import dev.glacierlabs.glaciertabletop.runtime.table.OpenTable;
import dev.glacierlabs.glaciertabletop.runtime.table.StakeService;
import dev.glacierlabs.glaciertabletop.runtime.table.TableEntities;
import dev.glacierlabs.glaciertabletop.runtime.table.TableListener;
import dev.glacierlabs.glaciertabletop.runtime.table.TableSettings;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import dev.glacierlabs.glaciertabletop.runtime.util.CommandLabel;
import dev.glacierlabs.glaciertabletop.runtime.util.DurationParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class TablesModule implements HubModule, TabletopApi, Listener {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private Tabletop hub;
    private LangText lang;

    private WorldTables worldTables;
    private boolean announce;

    @Override
    public String getId() {
        return ModuleIds.TABLES;
    }

    @Override
    public String getName() {
        return "Tables";
    }

    @Override
    public String getDescription() {
        return "The games menu, lobbies, invites, the match screen and tables placed in the world.";
    }

    @Override
    public Material icon() {
        return Material.CHISELED_BOOKSHELF;
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public void enable(ModuleContext context) {
        FileConfiguration config = context.getConfiguration().get();

        lang = new LangText(context.getMessages().get().getConfigurationSection("messages"));
        announce = config.getBoolean("announce-open-tables", true);
        TableEntities.purgeAll();
        hub = Tabletop.open(context.getPlugin(), lang,
                () -> context.activeFeature(ModuleIds.ECONOMY, StakeService.class).orElse(StakeService.FREE),
                new TableSettings(DurationParser.millis(config.get("open-table-expiry"), 300_000L),
                        DurationParser.millis(config.get("invite-expiry"), 60_000L),
                        config.getBoolean("safe-while-playing", true),
                        DurationParser.millis(config.get("combat-wait"), 10_000L)));
        hub.announcer(this::announce);
        context.onClose(hub::close);
        context.listen(new TableListener(hub));
        context.listen(this);
        context.command(new TablesCommand(context.getCommandMessages(), this, lang));
        worldTables = new WorldTables(context.getStorage(), lang,
                ServerIdentity.of(context.getPlugin().getDataFolder()));
        context.async(() -> {
            worldTables.load();
            Platform.runGlobal(worldTables::refresh);
        });
        context.onClose(worldTables::clear);
        context.repeat(this::sweep, 100L, 100L);
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            TabletopPlaceholders placeholders = new TabletopPlaceholders(context.getPlugin(), this);
            placeholders.register();
            context.onClose(placeholders::unregister);
        }
    }

    @Override
    public void disable() {
        hub = null;
    }

    WorldTables worldTables() {
        return worldTables;
    }

    private void sweep() {
        Tabletop current = hub;
        if (current == null) {
            return;
        }
        for (OpenTable table : current.lobby().sweep()) {
            for (UUID seat : table.seats()) {
                Player player = Bukkit.getPlayer(seat);
                if (player != null && !current.busy(seat)) {
                    player.sendMessage(lang.get(seat.equals(table.host()) ? "lobby.table-expired" : "lobby.table-closed"));
                }
            }
        }
        worldTables.refresh();
    }

    void openGames(Player player) {
        hub.openMenu(player, null);
    }

    void openLobby(Player player, String gameId) {
        Optional<GameDefinition> game = GameRegistry.get(gameId);
        if (game.isEmpty() || hub == null) {
            player.sendMessage(lang.get("world.unknown-game", "{game}", gameId));
            return;
        }
        if (!player.hasPermission(game.get().permission())) {
            player.sendMessage(lang.get("lobby.no-permission"));
            return;
        }
        hub.openMenu(player, game.get().id());
    }

    private void announce(Player host, GameDefinition game, long stake) {
        if (!announce) {
            return;
        }
        String shown = stake > 0 ? hub.stakes().format(stake) : lang.get("lobby.free");
        String line = lang.get("lobby.announce", "{player}", host.getName(), "{game}", game.name(), "{stake}", shown);
        Component message = LEGACY.deserialize(line)
                .hoverEvent(HoverEvent.showText(LEGACY.deserialize(lang.get("lobby.announce-hover"))))
                .clickEvent(ClickEvent.runCommand(CommandLabel.localize("/" + game.id())));
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online != host && online.hasPermission(game.permission())) {
                online.sendMessage(message);
            }
        }
    }

    @EventHandler(ignoreCancelled = false)
    public void onTableClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null || worldTables == null || hub == null
                || hub.onScreen(event.getPlayer().getUniqueId())) {
            return;
        }
        Optional<String> game = worldTables.gameAt(event.getClickedBlock());
        if (game.isPresent()) {
            event.setCancelled(true);
            openLobby(event.getPlayer(), game.get());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (hub != null) {
            hub.lobby().forget(event.getPlayer().getUniqueId());
        }
    }

    private boolean guarded(Block block) {
        return worldTables != null && worldTables.gameAt(block).isPresent();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!guarded(event.getBlock())) {
            return;
        }
        if (event.getPlayer().hasPermission(TablesCommand.EDIT)) {
            worldTables.remove(event.getBlock());
            event.getPlayer().sendMessage(lang.get("world.removed"));
        } else {
            event.setCancelled(true);
            event.getPlayer().sendMessage(lang.get("world.protected"));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::guarded);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::guarded);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::guarded)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::guarded)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (guarded(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @Override
    public boolean isAvailable() {
        return hub != null;
    }

    private Tabletop ready() {
        MainThreadGuard.requirePrimaryThread();
        Tabletop current = hub;
        if (current == null) {
            throw new FeatureUnavailableException(ModuleIds.TABLES);
        }
        return current;
    }

    @Override
    public List<GameInfo> getGames() {
        ready();
        return GameRegistry.all().stream().map(game -> {
            GameRules<?> rules = game.rules().get();
            return new GameInfo(game.id(), game.name(), rules.minSeats(), rules.maxSeats());
        }).toList();
    }

    @Override
    public List<TableInfo> getOpenTables() {
        return ready().lobby().tables(null).stream().map(table -> new TableInfo(table.id(), table.gameId(), table.host(),
                table.seats(), table.capacity(), table.stake())).toList();
    }

    @Override
    public Optional<String> getCurrentGame(UUID player) {
        return ready().runnerOf(player).filter(runner -> runner.match().seatOf(player) >= 0 && !runner.match().finished())
                .map(runner -> runner.definition().id());
    }

    @Override
    public boolean openMenu(Player player) {
        return open(player, null);
    }

    @Override
    public boolean openGame(Player player, String gameId) {
        GameDefinition game = GameRegistry.get(gameId.trim().toLowerCase(Locale.ROOT)).orElse(null);
        return game != null && player.hasPermission(game.permission()) && open(player, game.id());
    }

    private boolean open(Player player, String gameId) {
        Tabletop current = ready();
        if (current.busy(player.getUniqueId()) || current.fighting(player.getUniqueId())) {
            return false;
        }
        current.openMenu(player, gameId);
        return true;
    }

    @Override
    public Optional<PlayerStats> getStats(UUID player, String gameId) {
        ready();
        return Tabletop.statsSource().map(source -> source.line(player, gameId)).map(line ->
                new PlayerStats(line.wins(), line.losses(), line.draws(), line.rating(), line.best()));
    }

    @Override
    public List<RankedPlayer> getTopPlayers(String gameId, int limit) {
        ready();
        return Tabletop.statsSource().map(source -> source.top(gameId, limit)).orElse(List.of()).stream()
                .map(ranked -> new RankedPlayer(ranked.name(), ranked.rating(), ranked.wins())).toList();
    }
}
