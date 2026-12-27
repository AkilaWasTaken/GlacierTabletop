package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;

final class ClientVersion {
    private static final int MINECRAFT_1_21_2 = 768;

    private ClientVersion() {
    }

    static float textRise(Player player) {
        return textRise(protocol(player));
    }

    static float textRise(int protocol) {
        return protocol < MINECRAFT_1_21_2 ? SpriteTransforms.PIXEL : 0f;
    }

    private static int protocol(Player player) {
        Plugin via = Bukkit.getPluginManager().getPlugin("ViaVersion");
        if (via != null && via.isEnabled()) {
            try {
                ClassLoader classes = via.getClass().getClassLoader();
                Object api = classes.loadClass("com.viaversion.viaversion.api.Via").getMethod("getAPI").invoke(null);
                int version = (int) classes.loadClass("com.viaversion.viaversion.api.ViaAPI")
                        .getMethod("getPlayerVersion", UUID.class).invoke(api, player.getUniqueId());
                if (version > 0) {
                    return version;
                }
            } catch (ReflectiveOperationException | RuntimeException missing) {
                return player.getProtocolVersion();
            }
        }
        return player.getProtocolVersion();
    }
}
