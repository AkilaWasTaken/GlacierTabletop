package dev.glacierlabs.glaciertabletop.runtime.modules.tables;

import dev.glacierlabs.glaciertabletop.runtime.commands.BaseCommand;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandMessages;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import dev.glacierlabs.glaciertabletop.runtime.table.GameDefinition;
import dev.glacierlabs.glaciertabletop.runtime.table.GameRegistry;
import dev.glacierlabs.glaciertabletop.runtime.table.LangText;
import dev.glacierlabs.glaciertabletop.runtime.table.MatchRunner;
import dev.glacierlabs.glaciertabletop.runtime.table.Participant;
import dev.glacierlabs.glaciertabletop.runtime.table.Tabletop;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class TablesCommand extends BaseCommand {
    static final String EDIT = "glaciertabletop.manage.tables.edit";
    private static final String END = "glaciertabletop.manage.tables.end";
    private final TablesModule module;
    private final LangText lang;

    TablesCommand(CommandMessages messages, TablesModule module, LangText lang) {
        super("tabletop", messages);
        this.module = module;
        this.lang = lang;
        withPermission("glaciertabletop.members.tables.use");
        withUsage("tabletop [game|place|remove|end]");
        withDescriptions("Open the games screen, place tables in the world or end a match");
    }

    @Override
    public void execute(CommandSender sender, String[] arguments) {
        String action = arguments.length == 0 ? "" : arguments[0].toLowerCase(Locale.ROOT);
        if (action.equals("end")) {
            end(sender, arguments);
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(lang.get("lobby.players-only"));
            return;
        }
        switch (action) {
            case "" -> module.openGames(player);
            case "place", "remove" -> edit(player, action.equals("place"), arguments.length > 1 ? arguments[1] : "");
            default -> module.openLobby(player, action);
        }
    }

    private void edit(Player player, boolean place, String id) {
        if (!player.hasPermission(EDIT)) {
            player.sendMessage(lang.get("lobby.no-permission"));
            return;
        }
        Block block = player.getTargetBlockExact(6);
        if (block == null || block.getType().isAir()) {
            player.sendMessage(lang.get("world.no-block"));
            return;
        }
        if (!place) {
            player.sendMessage(lang.get(module.worldTables().remove(block) ? "world.removed" : "world.not-a-table"));
            return;
        }
        Optional<GameDefinition> game = GameRegistry.get(id.toLowerCase(Locale.ROOT));
        if (game.isEmpty()) {
            player.sendMessage(lang.get("world.unknown-game", "{game}", id));
            return;
        }
        module.worldTables().set(block, game.get().id());
        player.sendMessage(lang.get("world.placed", "{game}", game.get().name()));
    }

    private void end(CommandSender sender, String[] arguments) {
        if (!sender.hasPermission(END)) {
            sender.sendMessage(lang.get("lobby.no-permission"));
            return;
        }
        if (arguments.length < 2) {
            sender.sendMessage(lang.get("staff.usage-end"));
            return;
        }
        Player target = Bukkit.getPlayerExact(arguments[1]);
        if (target == null) {
            sender.sendMessage(lang.get("lobby.not-online", "{player}", arguments[1]));
            return;
        }
        Optional<MatchRunner> runner = Tabletop.get().flatMap(hub -> hub.runnerOf(target.getUniqueId()))
                .filter(running -> !running.match().finished());
        if (runner.isEmpty()) {
            sender.sendMessage(lang.get("staff.not-playing", "{player}", target.getName()));
            return;
        }
        MatchRunner ended = runner.get();
        String told = lang.get("staff.ended-for-you", "{game}", ended.definition().name());
        for (Participant seat : ended.match().seats()) {
            Player player = Bukkit.getPlayer(seat.id());
            if (player != null) {
                player.sendMessage(told);
            }
        }
        Platform.runGlobal(ended::shutdown);
        sender.sendMessage(lang.get("staff.ended", "{game}", ended.definition().name(), "{player}", target.getName()));
    }

    @Override
    protected List<String> completeArguments(CommandSender sender, String[] arguments) {
        List<String> out = new ArrayList<>();
        boolean staff = sender.hasPermission(END);
        if (arguments.length == 1 || arguments.length == 2 && arguments[0].equalsIgnoreCase("place")) {
            GameRegistry.all().forEach(game -> out.add(game.id()));
        }
        if (arguments.length == 1 && sender.hasPermission(EDIT)) {
            out.addAll(List.of("place", "remove"));
        }
        if (arguments.length == 1 && staff) {
            out.add("end");
        }
        if (arguments.length == 2 && arguments[0].equalsIgnoreCase("end") && staff) {
            for (MatchRunner runner : Tabletop.get().map(Tabletop::runners).orElse(List.of())) {
                runner.match().seats().forEach(seat -> out.add(seat.name()));
            }
        }
        return out;
    }
}
