package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;

public final class TableEntities {
    public static final NamespacedKey TAG = new NamespacedKey("glaciertabletop", "table");

    private TableEntities() {
    }

    public static void tag(Entity entity) {
        entity.setPersistent(false);
        entity.getPersistentDataContainer().set(TAG, PersistentDataType.BYTE, (byte) 1);
    }

    public static boolean tagged(Entity entity) {
        return entity.getPersistentDataContainer().has(TAG, PersistentDataType.BYTE);
    }

    public static void purgeAll() {
        if (Platform.isFolia()) {
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (tagged(entity)) {
                    entity.remove();
                }
            }
        }
    }

    public static void remove(Entity entity) {
        if (entity == null || Platform.halted() || !entity.isValid()) {
            return;
        }
        if (Platform.ownsEntity(entity)) {
            entity.remove();
        } else {
            Platform.runFor(entity, entity::remove);
        }
    }
}
