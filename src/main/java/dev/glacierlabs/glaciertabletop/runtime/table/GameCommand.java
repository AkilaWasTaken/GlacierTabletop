package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.util.CommandLabel;
import dev.glacierlabs.glaciertabletop.runtime.util.Sounds;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class GameCommand extends BaseCommand {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final List<String> ACTIONS = List.of("invite", "accept", "deny", "start", "leave", "rules");
    private static final Set<String> NAMED = Set.of("invite", "accept", "deny");
    private final GameDefinition game;

    GameCommand(GameDefinition definition, CommandMessages messages) {
        super(definition.id(), messages);
        this.game = definition;
        withPermission(definition.permission());
        withUsage("/" + getLabel() + " [invite|accept|deny|start|leave|rules]");
        withDescriptions("Play " + definition.name());
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        Tabletop hub = Tabletop.get().orElse(null);
        if (hub == null) {
            sender.sendMessage(color("&#E2E8F0&l✖ &#A0B4C8Tables are switched off right now."));
            return;
        }
        TableText text = hub.text();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(text.get("lobby.players-only"));
            return;
        }
        String value = arguments.length > 1 ? arguments[1] : null;
        switch (arguments.length == 0 ? "" : arguments[0].toLowerCase(Locale.ROOT)) {
            case "" -> hub.openMenu(player, game.id());
            case "invite" -> invite(hub, player, value, arguments.length > 2 ? arguments[2] : "0");
            case "accept" -> accept(hub, player, value);
            case "deny" -> deny(hub, player, value);
            case "start" -> start(hub, player, value == null ? "0" : value);
            case "leave" -> leave(hub, player);
            case "rules" -> {
                player.sendMessage(text.get("lobby.rules-header", "{game}", game.name()));
                for (String line : game.rulesText()) {
                    player.sendMessage(text.get("lobby.rules-line", "{line}", line));
                }
            }
            default -> player.sendMessage(text.get("lobby.usage", "{command}", getLabel()));
        }
    }

    private void invite(Tabletop hub, Player player, String name, String amount) {
        TableText text = hub.text();
        if (name == null) {
            player.sendMessage(text.get("lobby.usage-invite", "{command}", getLabel()));
            return;
        }
        Player target = Bukkit.getPlayerExact(name);
        if (target == null || !player.canSee(target)) {
            player.sendMessage(text.get("lobby.not-online", "{player}", name));
            return;
        }
        if (!target.hasPermission(game.permission())) {
            player.sendMessage(text.get("lobby.target-no-access", "{player}", target.getName()));
            return;
        }
        long stake = stake(amount);
        if (stake < 0) {
            player.sendMessage(text.get("lobby.bad-stake", "{value}", amount));
            return;
        }
        Refusal refusal = hub.lobby().invite(game, player, target, stake);
        if (refusal == null) {
            sendInvite(hub, game, player, target, stake);
        } else {
            refuse(player, hub, refusal, target.getName());
        }
    }

    private void accept(Tabletop hub, Player player, String name) {
        Player from = name == null ? null : Bukkit.getPlayerExact(name);
        if (name != null && from == null) {
            player.sendMessage(hub.text().get("lobby.not-online", "{player}", name));
            return;
        }
        Refusal refusal = hub.lobby().accept(player, from);
        if (refusal != null) {
            refuse(player, hub, refusal, from == null ? "" : from.getName());
        }
    }

    private void deny(Tabletop hub, Player player, String name) {
        TableText text = hub.text();
        Player from = name == null ? null : Bukkit.getPlayerExact(name);
        if (name != null && from == null) {
            player.sendMessage(text.get("lobby.not-online", "{player}", name));
            return;
        }
        Optional<UUID> denied = hub.lobby().deny(player, from == null ? null : from.getUniqueId());
        if (denied.isEmpty()) {
            player.sendMessage(text.get("lobby.no-invite"));
            return;
        }
        player.sendMessage(text.get("lobby.denied"));
        Player inviter = Bukkit.getPlayer(denied.get());
        if (inviter != null) {
            inviter.sendMessage(text.get("lobby.was-denied", "{player}", player.getName()));
        }
    }

    private void start(Tabletop hub, Player player, String amount) {
        long stake = stake(amount);
        if (stake < 0) {
            player.sendMessage(hub.text().get("lobby.bad-stake", "{value}", amount));
            return;
        }
        Lobby lobby = hub.lobby();
        boolean waiting = lobby.hosting(player.getUniqueId()).filter(table -> table.ready() && table.capacity() > 2).isPresent();
        Refusal refusal = waiting ? lobby.startNow(player) : lobby.open(game, player, stake);
        if (refusal != null) {
            refuse(player, hub, refusal, "");
        } else if (!waiting) {
            player.sendMessage(hub.text().get("lobby.table-open", "{game}", game.name()));
            hub.announce(player, game, stake);
        }
    }

    private void leave(Tabletop hub, Player player) {
        UUID id = player.getUniqueId();
        Optional<MatchRunner> runner = hub.runnerOf(id);
        if (runner.isPresent()) {
            runner.get().leave(player);
            return;
        }
        boolean host = hub.lobby().hosting(id).isPresent();
        String key = !hub.lobby().standUp(id) ? "nothing-to-leave" : host ? "table-closed" : "stood-up";
        player.sendMessage(hub.text().get("lobby." + key));
    }

    public static void sendInvite(Tabletop hub, GameDefinition game, Player player, Player target, long stake) {
        TableText text = hub.text();
        String shown = stake > 0 ? hub.stakes().format(stake) : text.get("lobby.free");
        player.sendMessage(text.get("lobby.invite-sent", "{player}", target.getName(), "{game}", game.name(),
                "{stake}", shown));
        target.sendMessage(text.get("lobby.invite-received", "{player}", player.getName(), "{game}", game.name(),
                "{stake}", shown));
        Component accept = link(text.get("lobby.accept-button"), text.get("lobby.accept-hover"),
                CommandLabel.localize("/" + game.id()) + " accept " + player.getName());
        Component deny = link(text.get("lobby.deny-button"), text.get("lobby.deny-hover"),
                CommandLabel.localize("/" + game.id()) + " deny " + player.getName());
        target.sendMessage(Component.text("  ").append(accept).append(Component.text("  ")).append(deny));
        Sounds.play(target, "BLOCK_NOTE_BLOCK_PLING", 1.4F);
    }

    static void refuse(Player player, Tabletop hub, Refusal refusal, String name) {
        player.sendMessage(describe(player, hub, refusal, name));
    }

    static String describe(Player player, Tabletop hub, Refusal refusal, String name) {
        TableText text = hub.text();
        String reason = refusal.reason();
        if (refusal.player() == null) {
            StakeService stakes = hub.stakes();
            return text.get("lobby." + reason, "{player}", name, "{min}", stakes.format(stakes.min()),
                    "{max}", stakes.format(stakes.max(player)));
        }
        if (refusal.player().equals(player.getUniqueId())) {
            return text.get("lobby." + switch (reason) {
                case "cannot-pay" -> "cannot-pay-self";
                case "seat-busy" -> "busy";
                case "seat-away" -> "away";
                default -> "fighting";
            });
        }
        Player blocked = Bukkit.getPlayer(refusal.player());
        return text.get("lobby." + reason, "{player}", blocked == null ? "?" : blocked.getName());
    }

    private static Component link(String label, String hover, String command) {
        return LEGACY.deserialize(label).hoverEvent(HoverEvent.showText(LEGACY.deserialize(hover)))
                .clickEvent(ClickEvent.runCommand(command));
    }

    static long stake(String raw) {
        String value = raw.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "");
        if (value.equals("free")) {
            return 0;
        }
        long unit = value.endsWith("k") ? 1_000 : value.endsWith("m") ? 1_000_000 : 1;
        if (unit > 1) {
            value = value.substring(0, value.length() - 1);
        }
        try {
            double amount = Double.parseDouble(value);
            return Double.isFinite(amount) && amount >= 0 ? Math.round(amount * unit) : -1;
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }

    @Override
    protected List<String> completeArguments(CommandSender sender, String[] arguments) {
        if (arguments.length == 1) {
            return ACTIONS;
        }
        if (arguments.length != 2 || !NAMED.contains(arguments[0].toLowerCase(Locale.ROOT))) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online != sender && (!(sender instanceof Player viewer) || viewer.canSee(online))) {
                names.add(online.getName());
            }
        }
        return names;
    }
}
