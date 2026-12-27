package dev.glacierlabs.glaciertabletop.runtime.modules.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.UUID;

final class VaultStakes implements StakeProvider {
    private final Economy economy;

    private VaultStakes(Economy economy) {
        this.economy = economy;
    }

    static StakeProvider find() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return null;
        }
        try {
            RegisteredServiceProvider<Economy> service = Bukkit.getServicesManager().getRegistration(Economy.class);
            return service == null || service.getProvider() == null ? null : new VaultStakes(service.getProvider());
        } catch (NoClassDefFoundError missing) {
            return null;
        }
    }

    private static OfflinePlayer player(UUID id) {
        return Bukkit.getOfflinePlayer(id);
    }

    @Override
    public String name() {
        return "vault";
    }

    @Override
    public boolean available() {
        return economy.isEnabled();
    }

    @Override
    public boolean take(UUID player, long amount) {
        return economy.has(player(player), amount) && economy.withdrawPlayer(player(player), amount).transactionSuccess();
    }

    @Override
    public void give(UUID player, long amount) {
        if (!economy.depositPlayer(player(player), amount).transactionSuccess()) {
            throw StakeProvider.refused(player, amount, null);
        }
    }

    @Override
    public String format(long amount) {
        return economy.format(amount);
    }
}
