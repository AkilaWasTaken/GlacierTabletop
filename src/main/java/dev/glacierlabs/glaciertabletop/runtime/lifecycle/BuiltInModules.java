package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import dev.glacierlabs.glaciertabletop.api.ModuleIds;
import dev.glacierlabs.glaciertabletop.runtime.commands.CommandRouter;
import dev.glacierlabs.glaciertabletop.runtime.games.battleship.BattleshipRules;
import dev.glacierlabs.glaciertabletop.runtime.games.checkers.CheckersRules;
import dev.glacierlabs.glaciertabletop.runtime.games.chess.ChessRules;
import dev.glacierlabs.glaciertabletop.runtime.games.dotsandboxes.DotsRules;
import dev.glacierlabs.glaciertabletop.runtime.games.fourinarow.FourInARowRules;
import dev.glacierlabs.glaciertabletop.runtime.games.mancala.MancalaRules;
import dev.glacierlabs.glaciertabletop.runtime.games.memory.MemoryRules;
import dev.glacierlabs.glaciertabletop.runtime.games.pig.PigRules;
import dev.glacierlabs.glaciertabletop.runtime.games.poker.PokerRules;
import dev.glacierlabs.glaciertabletop.runtime.games.reversi.ReversiRules;
import dev.glacierlabs.glaciertabletop.runtime.games.rps.RpsRules;
import dev.glacierlabs.glaciertabletop.runtime.games.tictactoe.TicTacToeRules;
import dev.glacierlabs.glaciertabletop.runtime.modules.battleship.BattleshipBoardView;
import dev.glacierlabs.glaciertabletop.runtime.modules.checkers.CheckersView;
import dev.glacierlabs.glaciertabletop.runtime.modules.chess.ChessView;
import dev.glacierlabs.glaciertabletop.runtime.modules.core.CoreModule;
import dev.glacierlabs.glaciertabletop.runtime.modules.dotsandboxes.DotsView;
import dev.glacierlabs.glaciertabletop.runtime.modules.economy.EconomyModule;
import dev.glacierlabs.glaciertabletop.runtime.modules.fourinarow.FourInARowView;
import dev.glacierlabs.glaciertabletop.runtime.modules.mancala.MancalaView;
import dev.glacierlabs.glaciertabletop.runtime.modules.memory.MemoryView;
import dev.glacierlabs.glaciertabletop.runtime.modules.pig.PigView;
import dev.glacierlabs.glaciertabletop.runtime.modules.poker.PokerView;
import dev.glacierlabs.glaciertabletop.runtime.modules.reversi.ReversiView;
import dev.glacierlabs.glaciertabletop.runtime.modules.rps.RpsView;
import dev.glacierlabs.glaciertabletop.runtime.modules.stats.StatsModule;
import dev.glacierlabs.glaciertabletop.runtime.modules.tables.TablesModule;
import dev.glacierlabs.glaciertabletop.runtime.modules.tictactoe.TicTacToeView;
import dev.glacierlabs.glaciertabletop.runtime.table.GameModule;
import org.bukkit.Material;

import java.util.List;

public final class BuiltInModules {
    public static final List<GameModule> GAMES = List.of(
            new GameModule(ModuleIds.CHESS, "Chess", "The classic. Full rules, castling and all.", Material.IRON_HORSE_ARMOR,
                    config -> new ChessRules(), ChessView::new),
            new GameModule(ModuleIds.CHECKERS, "Checkers", "Jump, capture and crown your pieces.", Material.SNOWBALL,
                    config -> new CheckersRules(), CheckersView::new),
            new GameModule(ModuleIds.FOUR_IN_A_ROW, "Four in a Row", "Drop discs and line up four.", Material.BLUE_GLAZED_TERRACOTTA,
                    config -> new FourInARowRules(), FourInARowView::new),
            new GameModule(ModuleIds.TIC_TAC_TOE, "Tic-Tac-Toe", "Three marks in a line, fast and simple.", Material.CRAFTING_TABLE,
                    config -> new TicTacToeRules(), TicTacToeView::new),
            new GameModule(ModuleIds.REVERSI, "Reversi", "Trap discs between yours to turn them.", Material.ENDER_PEARL,
                    config -> new ReversiRules(), ReversiView::new),
            new GameModule(ModuleIds.BATTLESHIP, "Battleship", "Hide your fleet and hunt theirs.", Material.OAK_BOAT,
                    config -> new BattleshipRules(), BattleshipBoardView::new),
            new GameModule(ModuleIds.POKER, "Poker", "Texas Hold'em for up to six players.", Material.GOLD_NUGGET,
                    config -> new PokerRules(config.getInt("start-chips", 1000), config.getInt("big-blind", 20),
                            config.getInt("blinds-up-every", 6), config.getInt("max-hands", 40), config.getInt("max-seats", 6)), PokerView::new),
            new GameModule(ModuleIds.ROCK_PAPER_SCISSORS, "Rock Paper Scissors", "Quick hands, best of three.", Material.SHEARS,
                    config -> new RpsRules(config.getInt("best-of", 3)), RpsView::new),
            new GameModule(ModuleIds.PIG, "Pig Dice", "Push your luck with up to six players.", Material.PORKCHOP,
                    config -> new PigRules(config.getInt("target", 50), config.getInt("max-seats", 6)), PigView::new),
            new GameModule(ModuleIds.MEMORY, "Memory", "Find more matching pairs.", Material.ITEM_FRAME,
                    config -> new MemoryRules(), MemoryView::new),
            new GameModule(ModuleIds.DOTS_AND_BOXES, "Dots and Boxes", "Draw lines, close boxes, claim the grid.", Material.STRING,
                    config -> new DotsRules(), DotsView::new),
            new GameModule(ModuleIds.MANCALA, "Mancala", "Sow seeds and fill your store.", Material.COCOA_BEANS,
                    config -> new MancalaRules(config.getInt("seeds", 4)), MancalaView::new));

    private BuiltInModules() {
    }

    public static void registerAll(ModuleManager modules, CommandRouter commands) {
        modules.register(new CoreModule(modules, commands));
        modules.register(new EconomyModule());
        modules.register(new TablesModule());
        modules.register(new StatsModule());
        GAMES.forEach(modules::register);
    }
}
