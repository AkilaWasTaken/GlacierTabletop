package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Lobby {
    private final Tabletop hub;
    private final long tableTtl;
    private final Invites invites;
    private final Map<String, OpenTable> tables = new ConcurrentHashMap<>();

    Lobby(Tabletop hub, long tableTtlMillis, long inviteTtlMillis) {
        this.hub = hub;
        this.tableTtl = tableTtlMillis;
        this.invites = new Invites(inviteTtlMillis);
    }

    public Refusal checkStake(Player player, long stake) {
        if (stake <= 0) {
            return null;
        }
        StakeService stakes = hub.stakes();
        if (!stakes.enabled()) {
            return Refusal.of("stakes-off");
        }
        if (stake < stakes.min()) {
            return Refusal.of("too-low");
        }
        if (stake > stakes.max(player)) {
            return Refusal.of("too-high");
        }
        return null;
    }

    public Refusal open(GameDefinition game, Player host, long stake) {
        if (hub.busy(host.getUniqueId())) {
            return Refusal.of("busy");
        }
        if (hosting(host.getUniqueId()).isPresent()) {
            return Refusal.of("already-hosting");
        }
        Refusal refusal = checkStake(host, stake);
        if (refusal != null) {
            return refusal;
        }
        if (seatedAt(host.getUniqueId()).isPresent()) {
            return Refusal.of("already-seated");
        }
        String id = UUID.randomUUID().toString().substring(0, 8);
        GameRules<?> rules = game.rules().get();
        tables.put(id, new OpenTable(id, game.id(), host.getUniqueId(), host.getName(), stake, System.currentTimeMillis(),
                rules.maxSeats(), rules.minSeats()));
        return null;
    }

    public Optional<OpenTable> hosting(UUID host) {
        return tables.values().stream().filter(table -> table.host().equals(host)).findFirst();
    }

    public boolean cancel(UUID host) {
        List<OpenTable> closing = new ArrayList<>();
        tables.values().removeIf(table -> {
            boolean mine = table.host().equals(host);
            if (mine) {
                closing.add(table);
            }
            return mine;
        });
        for (OpenTable table : closing) {
            for (UUID seat : table.seats()) {
                Player player = Bukkit.getPlayer(seat);
                if (player != null && !seat.equals(host)) {
                    player.sendMessage(hub.text().get("lobby.table-closed"));
                }
            }
        }
        return !closing.isEmpty();
    }

    public Optional<OpenTable> seatedAt(UUID player) {
        return tables.values().stream().filter(table -> table.seated(player)).findFirst();
    }

    public boolean standUp(UUID player) {
        Optional<OpenTable> table = seatedAt(player);
        if (table.isEmpty()) {
            return false;
        }
        if (table.get().host().equals(player)) {
            return cancel(player);
        }
        return table.get().leave(player);
    }

    public Refusal startNow(Player host) {
        Optional<OpenTable> table = hosting(host.getUniqueId());
        if (table.isEmpty()) {
            return Refusal.of("table-gone");
        }
        if (!table.get().ready()) {
            return Refusal.of("not-enough");
        }
        return launch(table.get(), host);
    }

    private Refusal launch(OpenTable table, Player caller) {
        GameDefinition game = GameRegistry.get(table.gameId()).orElse(null);
        if (game == null) {
            tables.remove(table.id());
            return Refusal.of("table-gone");
        }
        List<Player> players = new ArrayList<>();
        for (UUID seat : table.seats()) {
            Player player = Bukkit.getPlayer(seat);
            if (player == null) {
                unseat(table, seat);
                return Refusal.of("not-enough");
            }
            players.add(player);
        }
        Refusal refusal = hub.start(game, players, table.stake());
        if (refusal == null) {
            tables.remove(table.id());
        } else if (refusal.player() != null) {
            unseat(table, refusal.player());
            for (Player player : players) {
                if (player != caller) {
                    GameCommand.refuse(player, hub, refusal, "");
                }
            }
        }
        return refusal;
    }

    private void unseat(OpenTable table, UUID player) {
        if (table.host().equals(player)) {
            tables.remove(table.id());
        } else {
            table.leave(player);
        }
    }

    public List<OpenTable> tables(String gameId) {
        List<OpenTable> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (OpenTable table : tables.values()) {
            if ((gameId == null || table.gameId().equals(gameId)) && !table.expired(now, tableTtl)) {
                list.add(table);
            }
        }
        list.sort(Comparator.comparingLong(OpenTable::createdAt));
        return list;
    }

    public Refusal take(Player player, String tableId) {
        OpenTable table = tables.get(tableId);
        if (table == null || table.expired(System.currentTimeMillis(), tableTtl)) {
            return Refusal.of("table-gone");
        }
        if (table.host().equals(player.getUniqueId())) {
            return Refusal.of("own-table");
        }
        if (hub.busy(player.getUniqueId())) {
            return Refusal.of("busy");
        }
        if (seatedAt(player.getUniqueId()).isPresent()) {
            return Refusal.of("already-seated");
        }
        if (!GameRegistry.get(table.gameId()).map(game -> player.hasPermission(game.permission())).orElse(true)) {
            return Refusal.of("no-permission");
        }
        Player host = Bukkit.getPlayer(table.host());
        if (host == null || GameRegistry.get(table.gameId()).isEmpty()) {
            tables.remove(tableId);
            return Refusal.of("table-gone");
        }
        Refusal refusal = checkStake(player, table.stake());
        if (refusal != null) {
            return refusal;
        }
        if (!table.join(player.getUniqueId())) {
            return Refusal.of("table-gone");
        }
        if (table.full()) {
            return launch(table, player);
        }
        host.sendMessage(hub.text().get("lobby.seat-taken", "{player}", player.getName(),
                "{count}", String.valueOf(table.seats().size()), "{max}", String.valueOf(table.capacity())));
        return null;
    }

    public Refusal invite(GameDefinition game, Player from, Player to, long stake) {
        if (from.equals(to)) {
            return Refusal.of("self");
        }
        if (hub.busy(from.getUniqueId())) {
            return Refusal.of("busy");
        }
        if (hub.busy(to.getUniqueId())) {
            return Refusal.of("target-busy");
        }
        Refusal refusal = checkStake(from, stake);
        if (refusal != null) {
            return refusal;
        }
        return invites.invite(from.getUniqueId(), from.getName(), to.getUniqueId(), game.id(), stake, System.currentTimeMillis())
                ? null : Refusal.of("just-invited");
    }

    public Refusal accept(Player to, Player from) {
        long now = System.currentTimeMillis();
        Optional<Invites.Invite> latest = from == null ? invites.latest(to.getUniqueId(), now) : Optional.empty();
        UUID fromId = from != null ? from.getUniqueId() : latest.map(Invites.Invite::from).orElse(null);
        if (fromId == null) {
            return Refusal.of("no-invite");
        }
        Optional<Invites.Invite> invite = invites.accept(to.getUniqueId(), fromId, now);
        if (invite.isEmpty()) {
            return Refusal.of("no-invite");
        }
        Player inviter = Bukkit.getPlayer(fromId);
        Optional<GameDefinition> game = GameRegistry.get(invite.get().gameId());
        if (inviter == null || game.isEmpty()) {
            return Refusal.of("inviter-gone");
        }
        Refusal refusal = checkStake(to, invite.get().stake());
        if (refusal == null) {
            refusal = hub.start(game.get(), List.of(inviter, to), invite.get().stake());
        }
        if (refusal == null) {
            standUp(inviter.getUniqueId());
            standUp(to.getUniqueId());
        } else if (refusal.player() != null) {
            GameCommand.refuse(inviter, hub, refusal, "");
        }
        return refusal;
    }

    public List<Invites.Invite> invitesFor(Player player) {
        return invites.pending(player.getUniqueId(), System.currentTimeMillis());
    }

    public Optional<UUID> deny(Player to, UUID from) {
        long now = System.currentTimeMillis();
        UUID fromId = from != null ? from : invites.latest(to.getUniqueId(), now).map(Invites.Invite::from).orElse(null);
        return fromId != null && invites.deny(to.getUniqueId(), fromId) ? Optional.of(fromId) : Optional.empty();
    }

    public List<OpenTable> sweep() {
        long now = System.currentTimeMillis();
        List<OpenTable> gone = new ArrayList<>();
        tables.values().removeIf(table -> {
            for (UUID seat : table.seats()) {
                if (Bukkit.getPlayer(seat) == null || hub.busy(seat)) {
                    table.leave(seat);
                }
            }
            boolean expired = table.expired(now, tableTtl) || Bukkit.getPlayer(table.host()) == null
                    || hub.busy(table.host()) || GameRegistry.get(table.gameId()).isEmpty();
            if (expired) {
                gone.add(table);
            }
            return expired;
        });
        return gone;
    }

    public void forget(UUID player) {
        standUp(player);
        invites.forget(player);
    }
}
