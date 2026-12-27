package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.UUID;

public final class PlayerHeads {
    private PlayerHeads() {
    }

    public static ItemStack of(UUID player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        Player online = Bukkit.getPlayer(player);
        if (online != null && online.getPlayerProfile().hasTextures() && head.getItemMeta() instanceof SkullMeta meta) {
            meta.setPlayerProfile(online.getPlayerProfile());
            head.setItemMeta(meta);
        }
        return head;
    }
}
