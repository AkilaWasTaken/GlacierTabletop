package dev.glacierlabs.glaciertabletop.runtime.util.gui;

import dev.glacierlabs.glaciertabletop.runtime.util.TextRenderer;
import fr.mrmicky.fastinv.FastInv;
import fr.mrmicky.fastinv.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public abstract class AbstractFramedMenu extends FastInv {
    protected static final int SLOTS_PER_ROW = 9;

    protected final TextRenderer text;
    protected final Player viewer;

    private final MenuFrame frame;

    protected AbstractFramedMenu(int size, String title, TextRenderer text, Player viewer, MenuFrame frame) {
        super(size, title);
        this.text = text;
        this.viewer = viewer;
        this.frame = frame;
    }

    @Override
    protected final void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
    }

    @Override
    protected final void onDrag(InventoryDragEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void setItem(int slot, ItemStack item, Consumer<InventoryClickEvent> handler) {
        if (handler == null) {
            super.setItem(slot, item, null);
            return;
        }
        super.setItem(slot, item, event -> {
            if (event.getWhoClicked() != viewer) {
                return;
            }
            handler.accept(event);
        });
    }

    protected final void applyFiller() {
        if (!frame.fillerEnabled) {
            return;
        }
        ItemStack filler = new ItemBuilder(safeMaterial(frame.fillerMaterial, Material.LIGHT_GRAY_STAINED_GLASS_PANE))
                .name(render(frame.fillerName))
                .lore()
                .build();
        int size = getInventory().getSize();
        for (int slot = 0; slot < size; slot++) {
            setItem(slot, filler, event -> event.setCancelled(true));
        }
    }

    protected final void applyBorder(int... slots) {
        if (!frame.borderEnabled || slots.length == 0) {
            return;
        }
        ItemStack border = new ItemBuilder(safeMaterial(frame.borderMaterial, Material.GRAY_STAINED_GLASS_PANE))
                .name(render(frame.borderName))
                .lore()
                .build();
        for (int slot : slots) {
            setItem(slot, border, event -> event.setCancelled(true));
        }
    }

    protected static List<Integer> gridSlots(int firstRow, int lastRowInclusive) {
        List<Integer> slots = new ArrayList<>();
        for (int row = firstRow; row <= lastRowInclusive; row++) {
            for (int column = 1; column <= 7; column++) {
                slots.add(row * SLOTS_PER_ROW + column);
            }
        }
        return slots;
    }

    protected static int[] hollowBorderSlots(int rows) {
        List<Integer> slots = new ArrayList<>();
        for (int column = 0; column < SLOTS_PER_ROW; column++) {
            slots.add(column);
            slots.add((rows - 1) * SLOTS_PER_ROW + column);
        }
        for (int row = 1; row < rows - 1; row++) {
            slots.add(row * SLOTS_PER_ROW);
            slots.add(row * SLOTS_PER_ROW + 8);
        }
        int[] result = new int[slots.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = slots.get(i);
        }
        return result;
    }

    protected static Material safeMaterial(String name, Material fallback) {
        if (name == null || name.trim().isEmpty()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return material == null || material == Material.AIR ? fallback : material;
    }

    protected final String render(String raw) {
        return text.render(viewer, raw == null ? "" : raw);
    }

    protected final List<String> renderList(List<String> raw) {
        return text.render(viewer, raw);
    }

    protected final void setControlButton(int slot, Material material, String name, List<String> lore,
                                           Consumer<InventoryClickEvent> action) {
        ItemStack item = new ItemBuilder(material)
                .name(render(name))
                .lore(renderList(lore))
                .build();
        setItem(slot, item, event -> {
            event.setCancelled(true);
            action.accept(event);
        });
    }

    protected static int totalPages(int itemCount, int perPage) {
        int size = Math.max(1, perPage);
        return Math.max(1, (itemCount + size - 1) / size);
    }

    public static boolean acceptsClick(long lastClickNanos, long nowNanos, long cooldownNanos) {
        return lastClickNanos == 0L || nowNanos - lastClickNanos >= cooldownNanos;
    }
}
