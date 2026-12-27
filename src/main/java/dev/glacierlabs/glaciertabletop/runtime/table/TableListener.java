package dev.glacierlabs.glaciertabletop.runtime.table;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;

public final class TableListener implements Listener {
    private final Tabletop hub;

    public TableListener(Tabletop hub) {
        this.hub = hub;
    }

    private Optional<MatchRunner> runner(Player player) {
        return hub.runnerOf(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onRightClick(PlayerInteractEntityEvent event) {
        if (!TableEntities.tagged(event.getRightClicked()) && !hub.onScreen(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            route(event.getPlayer());
        }
    }

    private void route(Player player) {
        Optional<MatchRunner> runner = runner(player);
        if (runner.isPresent()) {
            runner.get().click(player);
        } else {
            hub.menuOf(player.getUniqueId()).ifPresent(MenuSession::click);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onLeftClick(PrePlayerAttackEntityEvent event) {
        if (!TableEntities.tagged(event.getAttacked()) && !hub.onScreen(event.getPlayer().getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        route(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onSwing(PlayerArmSwingEvent event) {
        if (event.getHand() == EquipmentSlot.HAND) {
            route(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onDismount(EntityDismountEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player player) || !TableEntities.tagged(event.getDismounted())) {
            return;
        }
        Optional<MatchRunner> runner = runner(player);
        if (runner.isPresent() && runner.get().owns(event.getDismounted())) {
            event.setCancelled(true);
            runner.get().sneak(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (TableEntities.tagged(event.getEntity()) || hub.settings().safe() && event.getEntity() instanceof Player player
                && hub.busy(player.getUniqueId()) && event.getCause() != EntityDamageEvent.DamageCause.KILL
                && event.getCause() != EntityDamageEvent.DamageCause.VOID) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            hub.closeMenu(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent event) {
        Entity source = event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter
                ? shooter : event.getDamager();
        if (event.getEntity() instanceof Player victim && source instanceof Player attacker && victim != attacker) {
            hub.hit(victim.getUniqueId());
            hub.hit(attacker.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (hub.settings().safe() && event.getTarget() instanceof Player player && hub.busy(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL && hub.onScreen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (hub.onScreen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            return;
        }
        Player player = event.getPlayer();
        Optional<MatchRunner> runner = runner(player);
        if (runner.isEmpty()) {
            hub.closeMenu(player.getUniqueId());
        } else if (runner.get().watching(player)) {
            runner.get().leave(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        hub.closeMenu(event.getPlayer().getUniqueId());
        runner(event.getPlayer()).ifPresent(runner -> runner.leave(event.getPlayer()));
        hub.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        runner(event.getEntity()).ifPresent(runner -> runner.leave(event.getEntity()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        runner(event.getPlayer()).ifPresent(runner -> runner.leave(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getFrom().getWorld() != event.getTo().getWorld()
                || event.getFrom().distanceSquared(event.getTo()) > 4) {
            runner(event.getPlayer()).ifPresent(runner -> runner.leave(event.getPlayer()));
        }
    }
}
