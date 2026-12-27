package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class MenuView {
    public static final int GAME = 1000;
    public static final int JOIN = 2000;
    public static final int WATCH = 3000;
    public static final int CHIP = 4000;
    public static final int CHALLENGE = 6000;
    public static final int MORE = 7000;
    public static final int TAB = 8000;
    public static final int CLOSE = -11;
    public static final int OPEN = -12;
    public static final int RULES = -13;
    public static final int START = -15;
    public static final int BACK = -16;
    public static final int ACCEPT = -17;
    public static final int DECLINE = -18;
    public static final int LIST_ROWS = 6;
    public static final int GAME_ROWS = 3;
    public static final int NEARBY = 4;
    public static final int TOP_ROWS = 10;
    static final double BOTTOM = 3.28;

    private static final double SPLIT = Chrome.SQUARE_SPLIT;
    private static final double LEFT = Theme.EDGE;
    private static final double RIGHT = SPLIT - Theme.EDGE;
    private static final double WIDTH = RIGHT - LEFT;
    private static final double STAGE = Chrome.paneCenter(SPLIT);
    private static final double STAGE_LEFT = SPLIT + 0.3;
    private static final double STAGE_RIGHT = Theme.WIDTH - 0.3;
    private static final double STAGE_WIDTH = STAGE_RIGHT - STAGE_LEFT;
    private static final double PAD = 0.07;
    private static final double HEADER = 0.46;
    private static final double LIST_END = 2.98;
    private static final double GRID = 1.2;
    private static final double GRID_HEIGHT = 0.42;
    private static final double ACTION = 0.32;
    private static final double LINE = 0.2;
    private static final int GAMES_SHOWN = 12;

    public enum Tab {
        GAMES, TABLES, RECORD
    }

    public record Nav(String label, int count) {
    }

    public record Invite(ItemStack head, String text) {
    }

    public record Head(List<Nav> tabs, Tab tab, String notice, Invite invite, int hover) {
    }

    public record Stage(String name, Palette palette, String about, String facts, Sample board) {
    }

    public record Tile(String name, String note, boolean allowed) {
    }

    public record Row(int id, ItemStack icon, String title, String detail, String stake, String action, boolean enabled) {
    }

    public record Rows(List<Row> rows, int page, int pages) {
    }

    public record Near(List<String> names, List<ItemStack> heads, int page, int pages) {
    }

    public record Host(String line, List<ItemStack> heads, int capacity, String start, boolean ready) {
        public Host {
            heads = List.copyOf(heads);
        }
    }

    public record Game(List<String> chips, int chip, Host host, List<String> rules, Rows tables, Near near) {
    }

    public record Best(String name, String rating) {
    }

    public record Record(List<String> values, List<Best> best) {
    }

    private final TableText text;
    private final Head head;
    private final Stage stage;
    private final Palette palette;
    private final List<Sprite> sprites = new ArrayList<>();
    private final List<Hotspot> hotspots = new ArrayList<>();

    private MenuView(TableText text, Head head, Stage stage, int pane) {
        this.text = text;
        this.head = head;
        this.stage = stage;
        this.palette = stage.palette();
        Chrome.backdrop(sprites, palette, SPLIT, pane);
        header();
        if (head.invite() != null) {
            invite(head.invite());
        }
    }

    public static Chrome.Frame games(TableText text, Head head, Stage stage, List<Tile> tiles) {
        MenuView view = new MenuView(text, head, stage, stage.palette().dark);
        view.board();
        view.index(tiles);
        view.footer(stage.about());
        return view.frame();
    }

    public static Chrome.Frame record(TableText text, Head head, Stage stage, List<Tile> tiles, Record record) {
        MenuView view = new MenuView(text, head, stage, stage.palette().deep());
        view.score(record);
        view.index(tiles);
        view.footer("");
        return view.frame();
    }

    public static Chrome.Frame list(TableText text, Head head, Stage stage, Rows rows) {
        MenuView view = new MenuView(text, head, stage, stage.palette().dark);
        view.board();
        view.tables(rows);
        view.notice();
        return view.frame();
    }

    public static Chrome.Frame game(TableText text, Head head, Stage stage, Game game) {
        MenuView view = new MenuView(text, head, stage,
                game.rules().isEmpty() ? stage.palette().dark : stage.palette().deep());
        if (game.rules().isEmpty()) {
            view.board();
        } else {
            view.rules(game.rules());
        }
        view.lobby(game);
        view.footer("");
        return view.frame();
    }

    private Chrome.Frame frame() {
        return new Chrome.Frame(sprites, hotspots);
    }

    private String say(String key, String... values) {
        return text.get("menu-screen." + key, values);
    }

    private void words(String key, double x, double y, int ink, String value, double room, double scale) {
        sprites.add(Sprite.left(key, x, y, 6, Theme.section(ink) + value, Glyphs.shrink(value, room, scale)));
    }

    private void wordsRight(String key, double x, double y, int ink, String value, double room, double scale) {
        sprites.add(Sprite.right(key, x, y, 6, Theme.section(ink) + value, Glyphs.shrink(value, room, scale)));
    }

    private boolean spot(int id, double left, double top, double width, double height) {
        hotspots.add(new Hotspot(id, left, top, width, height));
        if (head.hover() != id) {
            return false;
        }
        Chrome.look(sprites, left + width / 2, top + height / 2, width, height, 5, Theme.WHITE);
        return true;
    }

    private int ink(boolean over, int idle) {
        return over ? palette.ink() : idle;
    }

    private void rule(String key, double y) {
        Chrome.across(sprites, palette, key, SPLIT, y);
    }

    private void button(int id, String label, double left, double top, double width, boolean main, boolean enabled) {
        double x = left + width / 2;
        double y = top + ACTION / 2;
        sprites.add(Sprite.quad("button" + id, x, y, width, ACTION, 4, main && enabled ? palette.accent : palette.raised()));
        boolean over = enabled && spot(id, left, top, width, ACTION);
        String words = Theme.section(!enabled ? palette.dim() : ink(over || main, Theme.WHITE)) + label;
        sprites.add(Sprite.text("button-text" + id, x, y, 6, words, Glyphs.shrink(words, width - 0.2, 0.64)));
    }

    private static String count(Nav nav) {
        return nav.count() == 0 ? "" : nav.count() > 99 ? " 99+" : " " + nav.count();
    }

    private void header() {
        double middle = HEADER / 2;
        double x = LEFT - PAD;
        double close = SPLIT - HEADER;
        double gaps = head.tabs().size() * 2 * PAD;
        String all = head.tabs().stream().map(nav -> nav.label() + count(nav)).collect(Collectors.joining());
        double scale = Glyphs.shrink(all, close - x - gaps, 0.58);
        rule("head-line", HEADER);
        for (int i = 0; i < head.tabs().size(); i++) {
            Nav nav = head.tabs().get(i);
            boolean active = head.tab().ordinal() == i;
            double wide = Glyphs.width(nav.label() + count(nav), scale) + 2 * PAD;
            boolean over = spot(TAB + i, x, 0, wide, HEADER);
            sprites.add(Sprite.left("tab" + i, x + PAD, middle, 6, Theme.section(ink(over, active ? Theme.WHITE : palette.soft())) + nav.label()
                    + Theme.section(ink(over, palette.accent)) + count(nav), scale));
            if (active) {
                sprites.add(Sprite.quad("tab-mark", x + wide / 2, HEADER - 0.01, wide - 2 * PAD, 0.025, 6, palette.accent).withEffect(Sprite.Effect.SNAP));
            }
            x += wide;
        }
        int ink = ink(spot(CLOSE, close, 0, HEADER, HEADER), palette.soft());
        for (int i = 0; i < 2; i++) {
            sprites.add(Sprite.quad("close" + i, close + HEADER / 2, middle, 0.2, 0.016, 6 + i, ink).withRoll(i == 0 ? 45f : -45f));
        }
    }

    private void lines(String key, double top, int ink, String value, int most, double scale) {
        List<String> lines = Glyphs.wrap(value, WIDTH, scale);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            words(key + i, LEFT, top + i * scale * 0.31, ink, lines.get(i), WIDTH, scale);
        }
    }

    private boolean notice() {
        if (head.notice() != null) {
            lines("notice", 3.37, Theme.GOLD, head.notice(), 2, 0.46);
        }
        return head.notice() != null;
    }

    private void footer(String about) {
        if (notice()) {
            return;
        }
        if (!about.isEmpty()) {
            lines("about", 3.12, Theme.WHITE, about, 2, 0.46);
        }
        words("facts", LEFT, 3.44, palette.soft(), stage.facts(), WIDTH, 0.44);
    }

    private void invite(Invite invite) {
        double height = 0.5;
        double top = Theme.HEIGHT - height;
        double box = 0.68;
        double accept = Theme.WIDTH - 2 * box;
        sprites.add(Sprite.quad("invite-bar", STAGE, top + height / 2, Theme.HEIGHT, height, 18, palette.ink()));
        sprites.add(Sprite.item("invite-head", SPLIT + 0.24, top + height / 2, 22, invite.head(), 0.48).withEffect(Sprite.Effect.PULSE));
        double room = accept - SPLIT - 0.56;
        double scale = 0.48;
        while (Glyphs.wrap(invite.text(), room, scale).size() > 2) {
            scale *= 0.9;
        }
        List<String> lines = Glyphs.wrap(invite.text(), room, scale);
        for (int i = 0; i < lines.size(); i++) {
            sprites.add(Sprite.left("invite" + i, SPLIT + 0.46, top + height / 2 + (i - (lines.size() - 1) / 2.0) * 0.16, 22,
                    Theme.section(Theme.WHITE) + lines.get(i), Glyphs.shrink(lines.get(i), room, scale)));
        }
        answer(ACCEPT, say("accept"), accept, top, box, height, palette.accent, palette.ink());
        answer(DECLINE, say("decline"), accept + box, top, box, height, palette.field, Theme.WHITE);
    }

    private void answer(int id, String label, double left, double top, double width, double height, int fill, int ink) {
        boolean over = head.hover() == id;
        hotspots.add(new Hotspot(id, left, top, width, height));
        sprites.add(Sprite.quad("answer" + id, left + width / 2, top + height / 2, width, height, 20, over ? Theme.WHITE : fill));
        String words = Theme.section(ink(over, ink)) + label;
        sprites.add(Sprite.text("answer-text" + id, left + width / 2, top + height / 2, 22, words, Glyphs.shrink(words, width - 0.1, 0.54)));
    }

    private void board() {
        double ratio = stage.board().width() / stage.board().height();
        double height = Theme.HEIGHT - (ratio > 0.99 && ratio < 1.01 ? 0 : 0.36);
        stage.board().draw(sprites, STAGE, Theme.HEIGHT / 2, Theme.HEIGHT, height);
    }

    private void index(List<Tile> tiles) {
        double step = (LIST_END - HEADER) / Math.max(GAMES_SHOWN, tiles.size());
        for (int i = 0; i < tiles.size(); i++) {
            Tile tile = tiles.get(i);
            double y = HEADER + (i + 0.5) * step;
            boolean over = spot(GAME + i, 0, y - step / 2, SPLIT, step);
            boolean shown = tile.name().equals(stage.name());
            double room = WIDTH;
            if (!tile.note().isEmpty()) {
                wordsRight("index-note" + i, RIGHT, y, ink(over, tile.allowed() ? palette.accent : palette.dim()), tile.note(), 0.7, 0.48);
                room -= Math.min(0.7, Glyphs.width(tile.note(), 0.48)) + 0.1;
            }
            words("index" + i, LEFT, y, ink(over, shown ? palette.accent : tile.allowed() ? Theme.WHITE : palette.dim()), tile.name(), room, 0.62);
            rule("index-line" + i, y + step / 2);
        }
    }

    private void tables(Rows rows) {
        double step = (LIST_END - HEADER) / LIST_ROWS;
        for (int i = 0; i < rows.rows().size(); i++) {
            Row row = rows.rows().get(i);
            double y = HEADER + (i + 0.5) * step;
            boolean over = row.enabled() && spot(row.id(), 0, y - step / 2, SPLIT, step);
            double x = LEFT;
            if (row.icon() != null) {
                sprites.add(Sprite.item("row-icon" + i, x + 0.12, y, 6, row.icon(), 0.48));
                x += 0.34;
            }
            action("row", i, row, y, over);
            double room = RIGHT - 0.6 - x;
            words("row-name" + i, x, y - 0.08, ink(over, Theme.WHITE), row.title(), room, 0.58);
            words("row-detail" + i, x, y + 0.09, ink(over, palette.soft()), row.detail() + " · " + row.stake(), room, 0.44);
            rule("row-line" + i, y + step / 2);
        }
        if (rows.rows().isEmpty()) {
            words("list-empty", LEFT, 0.78, Theme.WHITE, say("no-tables-all"), WIDTH, 0.66);
            button(BACK, say("pick-game"), 0, 1.06, SPLIT, true, true);
        }
        more(0, rows.page(), rows.pages(), 3.12);
    }

    private void action(String key, int index, Row row, double y, boolean over) {
        wordsRight(key + "-action" + index, RIGHT, y, ink(over, row.enabled() ? palette.accent : palette.dim()), row.action(), 0.5, 0.5);
    }

    private void more(int section, int page, int pages, double y) {
        if (pages > 1) {
            String label = say("more", "{page}", String.valueOf(page + 1), "{pages}", String.valueOf(pages));
            double wide = Glyphs.width(label, 0.44);
            boolean over = spot(MORE + section, RIGHT - wide - PAD, y - 0.09, wide + 2 * PAD, 0.18);
            wordsRight("more" + section, RIGHT, y, ink(over, palette.accent), label, WIDTH, 0.44);
        }
    }

    private void lobby(Game game) {
        double y = HEADER + 0.13;
        String back = "‹ " + say("back");
        boolean over = spot(BACK, LEFT - PAD, HEADER + 0.02, Glyphs.width(back, 0.46) + 2 * PAD, 0.22);
        words("bar-back", LEFT, y, ink(over, palette.soft()), back, 1.4, 0.46);
        String other = say(game.rules().isEmpty() ? "how-to" : "hide-rules");
        double wide = Glyphs.width(other, 0.46);
        over = spot(RULES, RIGHT - wide - PAD, HEADER + 0.02, wide + 2 * PAD, 0.22);
        wordsRight("bar-rules", RIGHT, y, ink(over, palette.soft()), other, 1.4, 0.46);
        words("name", LEFT, 0.94, Theme.WHITE, stage.name(), WIDTH, 1.5);
        if (game.host() != null) {
            host(game.host());
        } else {
            stakes(game);
        }
        section(0, say("open-tables"), 2.06, game.tables().page(), game.tables().pages());
        for (int i = 0; i < game.tables().rows().size(); i++) {
            slim(i, game.tables().rows().get(i), 2.16 + (i + 0.5) * LINE);
        }
        if (game.tables().rows().isEmpty()) {
            words("table-none", LEFT, 2.16 + LINE / 2, Theme.WHITE, say("no-tables"), WIDTH, 0.5);
        }
        near(game.near());
    }

    private void section(int index, String label, double y, int page, int pages) {
        words("section" + index, LEFT, y, palette.soft(), label, 1.4, 0.44);
        more(index, page, pages, y);
    }

    private void slim(int index, Row row, double y) {
        boolean over = row.enabled() && spot(row.id(), 0, y - LINE / 2, SPLIT, LINE);
        double x = LEFT;
        if (row.icon() != null) {
            sprites.add(Sprite.item("table-icon" + index, x + 0.07, y, 6, row.icon(), 0.29));
            x += 0.21;
        }
        action("table", index, row, y, over);
        double end = RIGHT - 0.56;
        wordsRight("table-stake" + index, end, y, ink(over, palette.soft()), row.stake(), 0.55, 0.46);
        words("table-name" + index, x, y, ink(over, Theme.WHITE), row.title(), end - Math.min(0.55, Glyphs.width(row.stake(), 0.46)) - 0.08 - x, 0.5);
        rule("table-line" + index, y - LINE / 2);
    }

    private void near(Near near) {
        section(1, say("challenge"), 2.87, near.page(), near.pages());
        rule("near-line", 2.96);
        for (int i = 0; i < near.names().size(); i++) {
            double left = i % 2 * SPLIT / 2;
            double x = i % 2 == 0 ? LEFT : left + PAD;
            double y = 2.96 + (i / 2 + 0.5) * 0.16;
            boolean over = spot(CHALLENGE + i, left, y - 0.08, SPLIT / 2, 0.16);
            sprites.add(Sprite.item("near-head" + i, x + 0.06, y, 6, near.heads().get(i), 0.25));
            words("near" + i, x + 0.18, y, ink(over, Theme.WHITE), near.names().get(i), left + SPLIT / 2 - x - 0.24, 0.46);
        }
        if (near.names().isEmpty()) {
            words("near-none", LEFT, 3.06, Theme.WHITE, say("no-nearby"), WIDTH, 0.5);
        }
    }

    private void stakes(Game game) {
        int count = game.chips().size();
        rule("grid-line0", GRID);
        if (count < 2) {
            words("stake-free", LEFT, GRID + GRID_HEIGHT / 2, palette.soft(), say("all-free"), WIDTH, 0.5);
        }
        int across = Math.min(3, count);
        int down = (count + 2) / 3;
        double width = SPLIT / across;
        double height = GRID_HEIGHT / down;
        for (int i = 0; count > 1 && i < count; i++) {
            double x = (i % 3 + 0.5) * width;
            double y = GRID + (i / 3 + 0.5) * height;
            boolean picked = game.chip() == i;
            if (picked) {
                sprites.add(Sprite.quad("chip-picked", x, y, width, height, 4, palette.accent).withEffect(Sprite.Effect.SNAP));
            }
            boolean over = spot(CHIP + i, x - width / 2, y - height / 2, width, height);
            String label = Theme.section(ink(picked || over, Theme.WHITE)) + game.chips().get(i);
            sprites.add(Sprite.text("chip-text" + i, x, y, 6, label, Glyphs.shrink(label, width - 0.14, 0.5)));
        }
        if (count > 3) {
            rule("grid-line1", GRID + height);
        }
        for (int i = 1; i < across; i++) {
            sprites.add(Sprite.quad("grid-side" + i, i * width, GRID + GRID_HEIGHT / 2, Theme.HAIR, GRID_HEIGHT, 3, palette.line()));
        }
        button(OPEN, count < 2 ? say("open-table") : say("open-table") + " · " + game.chips().get(game.chip()), 0, GRID + GRID_HEIGHT, SPLIT, true, true);
    }

    private void host(Host host) {
        rule("grid-line0", GRID);
        double size = 0.2;
        for (int i = 0; i < Math.max(1, host.capacity()); i++) {
            double x = LEFT + size / 2 + i * (size + 0.05);
            if (i < host.heads().size()) {
                sprites.add(Sprite.item("seat-head" + i, x, GRID + 0.14, 6, host.heads().get(i), size * 2));
            } else {
                sprites.add(Sprite.quad("seat" + i, x, GRID + 0.14, size, size, 3, palette.raised()));
            }
        }
        words("seat-line", LEFT, GRID + 0.33, palette.soft(), host.line(), WIDTH, 0.46);
        boolean start = !host.start().isEmpty();
        double half = start ? SPLIT / 2 : SPLIT;
        if (start) {
            button(START, host.start(), 0, GRID + GRID_HEIGHT, half, true, host.ready());
        }
        button(OPEN, say("close-table"), SPLIT - half, GRID + GRID_HEIGHT, half, false, true);
    }

    private void rules(List<String> rules) {
        words("panel-title", STAGE_LEFT, 0.42, Theme.WHITE, say("how-to"), STAGE_WIDTH, 1.4);
        Chrome.numbered(sprites, palette, rules, STAGE_LEFT, 0.9, STAGE_WIDTH, head.invite() == null ? 3.4 : 3.0, 6, 0.54);
    }

    private void score(Record record) {
        words("panel-title", STAGE_LEFT, 0.42, Theme.WHITE, stage.name(), STAGE_WIDTH, 1.4);
        String[] labels = {"col-rating", "col-wins", "col-losses", "col-rate", "col-streak", "col-draws"};
        int[] order = {3, 0, 1, 4, 5, 2};
        double cell = STAGE_WIDTH / 3;
        for (int i = 0; i < labels.length; i++) {
            double x = STAGE_LEFT + i % 3 * cell;
            double y = 0.93 + i / 3 * 0.46;
            words("score" + i, x, y, i == 0 ? palette.accent : Theme.WHITE, record.values().get(order[i]), cell - 0.1, 1.0);
            words("score-label" + i, x, y + 0.19, palette.soft(), say(labels[i]), cell - 0.1, 0.44);
        }
        words("best-title", STAGE_LEFT, 1.82, palette.soft(), say("top"), STAGE_WIDTH, 0.5);
        double step = 0.155;
        double top = 1.93;
        for (int i = 0; i < record.best().size(); i++) {
            Best best = record.best().get(i);
            double y = top + (i + 0.5) * step;
            sprites.add(Sprite.quad("best-line" + i, STAGE, y - step / 2, STAGE_WIDTH, Theme.HAIR, 3, palette.line()));
            words("best-rank" + i, STAGE_LEFT, y, palette.dim(), String.valueOf(i + 1), 0.2, 0.46);
            words("best" + i, STAGE_LEFT + 0.24, y, Theme.WHITE, best.name(), STAGE_WIDTH - 0.8, 0.46);
            wordsRight("best-rating" + i, STAGE_RIGHT, y, palette.accent, best.rating(), 0.4, 0.46);
        }
        if (record.best().isEmpty()) {
            words("best-none", STAGE_LEFT, 2.02, Theme.WHITE, say("no-top"), STAGE_WIDTH, 0.5);
        }
    }
}
