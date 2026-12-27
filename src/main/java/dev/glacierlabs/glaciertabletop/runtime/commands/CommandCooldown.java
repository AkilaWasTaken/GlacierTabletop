package dev.glacierlabs.glaciertabletop.runtime.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class CommandCooldown {
    private final Map<UUID, Long> readyAt = new ConcurrentHashMap<>();

    synchronized boolean blocks(CommandSender sender, int seconds, CommandMessages messages) {
        if (seconds <= 0 || !(sender instanceof Player)) {
            return false;
        }

        long now = System.currentTimeMillis();
        discardExpired(now);
        UUID playerId = ((Player) sender).getUniqueId();
        long ready = readyAt.getOrDefault(playerId, 0L);
        if (ready > now) {
            long remaining = Math.max(1L, (ready - now + 999L) / 1_000L);
            sender.sendMessage(messages.color(messages.get(
                    "messages.cooldown",
                    "&#A0B4C8&l◷ &#94A3B8Wait &#E2E8F0{seconds}s &#94A3B8before using this again."
            ).replace("{seconds}", String.valueOf(remaining)).replace("%seconds%", String.valueOf(remaining))));
            return true;
        }

        readyAt.put(playerId, now + seconds * 1_000L);
        return false;
    }

    private void discardExpired(long now) {
        Iterator<Long> iterator = readyAt.values().iterator();
        while (iterator.hasNext()) {
            if (iterator.next() <= now) {
                iterator.remove();
            }
        }
    }
}
