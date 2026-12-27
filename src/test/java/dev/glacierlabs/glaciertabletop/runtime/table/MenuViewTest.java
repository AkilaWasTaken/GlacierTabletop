package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuViewTest {
    private static final ItemStack ITEM = new ItemStack(Material.STICK);
    private static final String LONG = "WWWWWWWWWWWWWWWW";
    private final Set<String> missing = new TreeSet<>();
    private final TableText text = GameScreens.tables(missing);

    @AfterEach
    void everyWordIsTranslated() {
        assertEquals(Set.of(), missing);
    }

    private static MenuView.Head head(MenuView.Tab tab, MenuView.Invite invite, int hover) {
        return new MenuView.Head(List.of(new MenuView.Nav("Games", 0), new MenuView.Nav("Tables", 120),
                new MenuView.Nav("Record", 0)), tab, "A very long footer line ".repeat(9), invite, hover);
    }

    private static MenuView.Stage stage() {
        return new MenuView.Stage("Rock Paper Scissors!", Palette.CHESS, "Nine boards, one big game. ".repeat(6),
                "2-6 players · Rating 2400 · 1200 won · 1100 lost", Sample.of(List.of(Sprite.quad("plate", 1, 1, 2, 2, 3, Theme.WHITE)), 2));
    }

    private static List<MenuView.Tile> tiles(String note) {
        return Collections.nCopies(GameScreens.GAMES.size(), new MenuView.Tile("Rock Paper Scissors!", note, true));
    }

    private static Set<Integer> ids(Chrome.Frame frame) {
        return Set.copyOf(frame.hotspots().stream().map(Hotspot::id).toList());
    }

    private static List<MenuView.Row> rows(int first, int count) {
        List<MenuView.Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(new MenuView.Row(first + i, ITEM, LONG, "Rock Paper Scissors! · 6/6", "$100,000,000.00", "Leave seat", i != 1));
        }
        return rows;
    }

    private static MenuView.Game game(MenuView.Host host, List<String> rules) {
        return new MenuView.Game(Collections.nCopies(6, "$100,000,000.00"), 2, host, rules,
                new MenuView.Rows(rows(MenuView.JOIN, MenuView.GAME_ROWS), 0, 12),
                new MenuView.Near(Collections.nCopies(MenuView.NEARBY, LONG), Collections.nCopies(MenuView.NEARBY, ITEM), 1, 3));
    }

    private static void check(String where, Chrome.Frame frame) {
        GameScreensTest.check(where, frame);
        List<Hotspot> spots = frame.hotspots();
        assertTrue(spots.stream().filter(spot -> spot.id() != MenuView.ACCEPT && spot.id() != MenuView.DECLINE)
                .allMatch(spot -> spot.y() + spot.height() <= MenuView.BOTTOM + 1e-9), where + " runs into the footer");
        for (int i = 0; i < spots.size(); i++) {
            for (int j = i + 1; j < spots.size(); j++) {
                Hotspot a = spots.get(i);
                Hotspot b = spots.get(j);
                boolean apart = a.x() + a.width() <= b.x() + 1e-9 || b.x() + b.width() <= a.x() + 1e-9
                        || a.y() + a.height() <= b.y() + 1e-9 || b.y() + b.height() <= a.y() + 1e-9;
                assertTrue(apart, where + ": " + a + " covers " + b);
            }
        }
    }

    @Test
    void everyGameIsOneClickAway() {
        Chrome.Frame frame = MenuView.games(text, head(MenuView.Tab.GAMES, null, MenuView.GAME + 3), stage(), tiles("120 open"));
        check("games", frame);
        for (int i = 0; i < GameScreens.GAMES.size(); i++) {
            assertTrue(ids(frame).contains(MenuView.GAME + i));
        }
    }

    @Test
    void lobbyOffersStakesTablesAndChallenges() {
        Chrome.Frame frame = MenuView.game(text, head(MenuView.Tab.GAMES, new MenuView.Invite(ITEM, LONG + " invites you to "
                + "Rock Paper Scissors! · $100,000,000.00"), MenuView.OPEN), stage(), game(null, List.of()));
        check("lobby", frame);
        assertTrue(ids(frame).containsAll(Set.of(MenuView.OPEN, MenuView.RULES, MenuView.BACK, MenuView.CHIP + 5,
                MenuView.JOIN, MenuView.CHALLENGE + MenuView.NEARBY - 1, MenuView.ACCEPT, MenuView.DECLINE)));
        assertFalse(ids(frame).contains(MenuView.JOIN + 1));
    }

    @Test
    void longListsHaveMorePages() {
        assertTrue(ids(MenuView.game(text, head(MenuView.Tab.GAMES, null, 0), stage(), game(null, List.of())))
                .containsAll(Set.of(MenuView.MORE, MenuView.MORE + 1)));
        assertEquals(1, MenuSession.pageCount(0, 7));
        assertEquals(1, MenuSession.pageCount(7, 7));
        assertEquals(2, MenuSession.pageCount(8, 7));
    }

    @Test
    void hostSeesSeatsAndCanOnlyStartWhenReady() {
        MenuView.Host waiting = new MenuView.Host("Poker · Free · waiting for players", List.of(ITEM), 6, "Start · 1/6", false);
        MenuView.Host ready = new MenuView.Host("Poker · Free · waiting for players", List.of(ITEM, ITEM), 6, "Start · 2/6", true);
        Chrome.Frame first = MenuView.game(text, head(MenuView.Tab.GAMES, null, 0), stage(), game(waiting, List.of()));
        Chrome.Frame second = MenuView.game(text, head(MenuView.Tab.GAMES, null, 0), stage(), game(ready, List.of()));
        check("host", second);
        assertFalse(ids(first).contains(MenuView.START));
        assertTrue(ids(second).contains(MenuView.START));
        assertFalse(ids(second).contains(MenuView.CHIP));
    }

    @Test
    void rulesOfEveryGameFit() {
        for (GameModule module : GameScreens.GAMES) {
            List<String> rules = GameScreens.yaml("lang/en/" + module.getId() + ".yml").getStringList("messages.rules");
            Chrome.Frame frame = MenuView.game(text, head(MenuView.Tab.GAMES, null, 0), stage(), game(null, rules));
            check(module.getId() + " rules", frame);
            assertTrue(frame.sprites().stream().filter(sprite -> sprite.key().startsWith("rules-")).allMatch(sprite -> sprite.y() < Theme.HEIGHT - 0.1));
        }
    }

    @Test
    void listsAndRecordsAreSound() {
        check("list", MenuView.list(text, head(MenuView.Tab.TABLES, null, 0), stage(),
                new MenuView.Rows(rows(MenuView.JOIN, MenuView.LIST_ROWS), 0, 4)));
        check("record", MenuView.record(text, head(MenuView.Tab.RECORD, null, MenuView.GAME), stage(), tiles("2400"),
                new MenuView.Record(List.of("9999", "9999", "9999", "2400", "100%", "999"),
                        Collections.nCopies(MenuView.TOP_ROWS, new MenuView.Best(LONG, "2400")))));
    }

    @Test
    void stakeStepsNeverDropBelowTheMinimum() {
        assertEquals(10, MenuSession.nice(10));
        assertEquals(15, MenuSession.nice(13));
        assertEquals(12, Math.min(12, MenuSession.nice(12)));
        assertTrue(MenuSession.nice(1249) >= 1249);
    }
}
