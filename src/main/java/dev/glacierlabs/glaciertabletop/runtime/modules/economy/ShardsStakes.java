package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

final class ShardsStakes implements StakeProvider {
    private static final String API = "dev.glacierlabs.glaciershards.api.GlacierShardsApi";
    private static final String WALLET = "dev.glacierlabs.glaciershards.api.wallet.WalletApi";
    private static final String CAUSE = "dev.glacierlabs.glaciershards.api.wallet.ChangeCause";
    private static final String DETAIL = "GlacierTabletop";

    private final Object shards;
    private final Method walletApi;
    private final Class<?> walletType;
    private final Enum<?> cause;

    ShardsStakes(Object shards, Method walletApi, Class<?> walletType, Enum<?> cause) {
        this.shards = shards;
        this.walletApi = walletApi;
        this.walletType = walletType;
        this.cause = cause;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static StakeProvider find() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("GlacierShards");
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        try {
            ClassLoader loader = plugin.getClass().getClassLoader();
            Class<?> api = Class.forName(API, true, loader);
            Object shards = Bukkit.getServicesManager().load((Class) api);
            if (shards == null) {
                return null;
            }
            Class<? extends Enum> causes = (Class<? extends Enum>) Class.forName(CAUSE, true, loader);
            return new ShardsStakes(shards, api.getMethod("getWalletApi"), Class.forName(WALLET, true, loader),
                    Enum.valueOf(causes, "PLUGIN"));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError missing) {
            return null;
        }
    }

    private Object wallet() {
        try {
            Object value = walletApi.invoke(shards);
            return value instanceof Optional<?> optional ? optional.orElse(null) : null;
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }

    private Object call(String method, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        Object wallet = wallet();
        return wallet == null ? null : walletType.getMethod(method, types).invoke(wallet, args);
    }

    private boolean move(String method, UUID player, long amount) throws ReflectiveOperationException {
        return Boolean.TRUE.equals(call(method, new Class<?>[]{UUID.class, long.class, cause.getDeclaringClass(), String.class},
                player, amount, cause, DETAIL));
    }

    @Override
    public String name() {
        return "glaciershards";
    }

    @Override
    public boolean available() {
        return wallet() != null;
    }

    @Override
    public boolean take(UUID player, long amount) {
        try {
            return move("withdraw", player, amount);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return false;
        }
    }

    @Override
    public void give(UUID player, long amount) {
        try {
            if (move("deposit", player, amount)) {
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException failed) {
            throw StakeProvider.refused(player, amount, failed);
        }
        throw StakeProvider.refused(player, amount, null);
    }

    @Override
    public String format(long amount) {
        try {
            Object text = call("format", new Class<?>[]{long.class}, amount);
            return text == null ? amount + " shards" : text.toString();
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return amount + " shards";
        }
    }
}
