package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.UUID;

final class PlayerPointsStakes implements StakeProvider {
    private static final long LARGEST = Integer.MAX_VALUE / 6;
    private final Object api;
    private final Method look;
    private final Method take;
    private final Method give;

    private PlayerPointsStakes(Object api) throws ReflectiveOperationException {
        this.api = api;
        Class<?> type = api.getClass();
        this.look = type.getMethod("look", UUID.class);
        this.take = type.getMethod("take", UUID.class, int.class);
        this.give = type.getMethod("give", UUID.class, int.class);
    }

    static StakeProvider find() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("PlayerPoints");
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        try {
            Object api = plugin.getClass().getMethod("getAPI").invoke(plugin);
            return api == null ? null : new PlayerPointsStakes(api);
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return null;
        }
    }

    @Override
    public String name() {
        return "playerpoints";
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public boolean take(UUID player, long amount) {
        try {
            return amount <= LARGEST && ((Number) look.invoke(api, player)).longValue() >= amount
                    && Boolean.TRUE.equals(take.invoke(api, player, (int) amount));
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return false;
        }
    }

    @Override
    public void give(UUID player, long amount) {
        try {
            if (Boolean.TRUE.equals(give.invoke(api, player, Math.toIntExact(amount)))) {
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException failed) {
            throw StakeProvider.refused(player, amount, failed);
        }
        throw StakeProvider.refused(player, amount, null);
    }

    @Override
    public String format(long amount) {
        return amount + (amount == 1 ? " point" : " points");
    }
}
