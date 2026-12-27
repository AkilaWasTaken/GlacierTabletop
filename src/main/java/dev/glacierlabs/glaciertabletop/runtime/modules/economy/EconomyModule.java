package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.runtime.games.Outcome;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.HubModule;
import dev.glacierlabs.glaciertabletop.runtime.lifecycle.ModuleContext;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.storage.ServerIdentity;
import dev.glacierlabs.glaciertabletop.runtime.table.MatchResultData;
import dev.glacierlabs.glaciertabletop.runtime.table.StakeService;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import dev.glacierlabs.glaciertabletop.runtime.util.ModuleText;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;

public final class EconomyModule implements HubModule, StakeService {
    private static final long LARGEST = Long.MAX_VALUE / 1000;
    private volatile StakeProvider provider;
    private volatile Escrow escrow;
    private volatile Escrow opening;
    private volatile ModuleText text;
    private volatile long minStake;
    private volatile long maxStake;
    private volatile int feePercent;
    private volatile Map<String, Long> feeRanks = Map.of();
    private volatile Map<String, Long> stakeLimits = Map.of();

    @Override
    public String getId() {
        return ModuleIds.ECONOMY;
    }

    @Override
    public String getName() {
        return "Economy";
    }

    @Override
    public String getDescription() {
        return "Stakes, the pot and the server fee, paid in shards, Vault money or points.";
    }

    @Override
    public Material icon() {
        return Material.GOLD_INGOT;
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public void enable(ModuleContext context) {
        FileConfiguration config = context.getConfiguration().get();
        text = new ModuleText(context.getMessages(), context.getText());
        minStake = Math.max(1, config.getLong("stakes.min", 10));
        maxStake = Math.max(minStake, config.getLong("stakes.max", 100000));
        feePercent = config.getInt("fee.percent", 0);
        feeRanks = ranks(config.getMapList("fee.ranks"), "percent");
        stakeLimits = ranks(config.getMapList("stakes.limits"), "max");
        context.onClose(() -> Tabletop.get().ifPresent(Tabletop::endStaked));
        context.later(() -> connect(context, config.getString("provider", "auto")), 1L);
    }

    private void connect(ModuleContext context, String wanted) {
        String name = wanted.trim().toLowerCase(Locale.ROOT);
        StakeProvider found = choose(name);
        if (found == null) {
            context.getPlugin().getLogger().info(name.equals("none") ? "Stakes are off, so every table plays free."
                    : "No currency found for provider '" + name + "', so every table plays free.");
            return;
        }
        Escrow opened = new Escrow(context.getStorage(), found, ServerIdentity.of(context.getPlugin().getDataFolder()));
        opening = opened;
        context.async(() -> {
            List<Escrow.Held> unfinished;
            try {
                unfinished = opened.claimUnfinished();
            } catch (RuntimeException failed) {
                context.getPlugin().getLogger().log(Level.WARNING, "Stakes stay off, because open stakes can't be read "
                        + "from the database. Every table plays free until the next restart.", failed);
                return;
            }
            Platform.runGlobal(() -> open(context, found, opened, unfinished));
        });
    }

    private void open(ModuleContext context, StakeProvider found, Escrow opened, List<Escrow.Held> unfinished) {
        if (opening != opened) {
            return;
        }
        provider = found;
        escrow = opened;
        context.getPlugin().getLogger().info("Stakes are paid with " + found.name() + ".");
        if (!unfinished.isEmpty()) {
            context.getPlugin().getLogger().info("Unfinished matches refunded: " + opened.refund(unfinished) + " of "
                    + unfinished.size());
        }
    }

    @Override
    public void disable() {
        opening = null;
        escrow = null;
        provider = null;
    }

    private static StakeProvider choose(String name) {
        Map<String, Supplier<StakeProvider>> known = new LinkedHashMap<>();
        known.put("glaciershards", ShardsStakes::find);
        known.put("vault", VaultStakes::find);
        known.put("playerpoints", PlayerPointsStakes::find);
        if (name.equals("none")) {
            return null;
        }
        if (known.containsKey(name)) {
            return known.get(name).get();
        }
        return known.values().stream().map(Supplier::get).filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static Map<String, Long> ranks(List<Map<?, ?>> entries, String key) {
        Map<String, Long> ranks = new LinkedHashMap<>();
        for (Map<?, ?> entry : entries) {
            if (entry.get("permission") != null && entry.get(key) instanceof Number number) {
                ranks.put(entry.get("permission").toString(), number.longValue());
            }
        }
        return ranks;
    }

    @Override
    public boolean enabled() {
        StakeProvider current = provider;
        return escrow != null && current != null && current.available();
    }

    @Override
    public String format(long amount) {
        StakeProvider current = provider;
        return current == null ? String.valueOf(amount) : current.format(amount);
    }

    @Override
    public long min() {
        return minStake;
    }

    @Override
    public long max(Player player) {
        long best = maxStake;
        for (Map.Entry<String, Long> limit : stakeLimits.entrySet()) {
            if (limit.getValue() > best && player.hasPermission(limit.getKey())) {
                best = limit.getValue();
            }
        }
        return Math.min(best, LARGEST);
    }

    @Override
    public UUID hold(String matchId, List<UUID> seats, long each) {
        Escrow current = escrow;
        if (current == null || !enabled()) {
            return seats.isEmpty() ? null : seats.get(0);
        }
        return current.hold(matchId, seats, each).orElse(null);
    }

    @Override
    public Payout settle(MatchResultData result) {
        Escrow current = escrow;
        if (current == null) {
            return Payout.NONE;
        }
        UUID winner = result.winner();
        if (result.voided() || result.outcome().kind() != Outcome.Kind.WIN || winner == null) {
            List<UUID> returned = current.refund(result.matchId());
            for (UUID player : returned) {
                tell(player, "returned", result.stakeEach());
            }
            return new Payout(null, 0, returned, result.stakeEach());
        }
        Player online = Bukkit.getPlayer(winner);
        int percent = Fees.percent(feePercent, feeRanks, permission -> online != null && online.hasPermission(permission));
        long prize = current.payWinner(result.matchId(), winner, percent);
        if (prize > 0) {
            tell(winner, "won", prize);
        }
        return new Payout(winner, prize, List.of(), result.stakeEach());
    }

    private void tell(UUID player, String key, long amount) {
        Player online = Bukkit.getPlayer(player);
        if (online != null) {
            text.send(online, key, "{amount}", format(amount));
        }
    }
}
