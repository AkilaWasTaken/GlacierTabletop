package dev.glacierlabs.glaciertabletop.runtime.util.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;

import java.lang.reflect.Method;

public final class InventoryViews {
    private static final Method TOP_INVENTORY = topMethod();

    private InventoryViews() {
    }

    public static Inventory top(Player player) {
        InventoryView view = player.getOpenInventory();
        if (view == null) {
            return null;
        }
        try {
            return (Inventory) TOP_INVENTORY.invoke(view);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not read the player's top inventory", error);
        }
    }

    public static InventoryHolder holder(Player player) {
        Inventory top = top(player);
        return top == null ? null : top.getHolder();
    }

    private static Method topMethod() {
        try {
            return InventoryView.class.getMethod("getTopInventory");
        } catch (NoSuchMethodException missingApi) {
            throw new IllegalStateException("The InventoryView API is not supported", missingApi);
        }
    }
}
