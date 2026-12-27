package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Chrome {
    static final double SQUARE_SPLIT = Theme.WIDTH - Theme.HEIGHT;
    static final double WIDE_SPLIT = 2.0;
    public static final int BOARD_LAYER_SHIFT = 4;
    public static final int BOARD_LAYER_CAP = 17;
    public static final int CURSOR_LAYER = 18;
    public static final int OVERLAY_LAYER = 24;
    public static final int DANGER_SECONDS = 5;

    private static final double PANEL = 1.16;
    private static final double BUTTON_HEIGHT = 0.28;
    private static final double LINE = 0.15;
    private static final double LINE_SCALE = 0.46;
    private static final int CONFETTI = 26;
    private static final int[] CONFETTI_COLOURS = {Theme.GOLD, 0xFFFF6B5E, Theme.WHITE, 0xFF5CB8FF, 0xFF63D68F};

    public record Player(String name, int color, ItemStack head, String note, String time, boolean active, boolean out) {
    }

    public record Button(int id, String label, boolean enabled, boolean main) {
    }

    public record Result(String title, String reason, boolean won, List<String> gains, boolean party) {
        public Result {
            gains = List.copyOf(gains);
        }
    }

    public record Rules(String title, List<String> lines) {
        public Rules {
            lines = List.copyOf(lines);
        }
    }

    public record Model(String title, Palette palette, double split, String stake, List<Player> players, boolean mine,
                        int secondsLeft, int turnSeconds, String status, boolean notice, List<String> side,
                        List<Button> buttons, List<String> choices, int hover, Result result, Rules rules) {
    }

    public record Frame(List<Sprite> sprites, List<Hotspot> hotspots) {
    }

    private Chrome() {
    }

    static double split(double width, double height) {
        return width <= height * 1.1 ? SQUARE_SPLIT : WIDE_SPLIT;
    }

    static double paneCenter(double split) {
        return (split + Theme.WIDTH) / 2;
    }

    public static Frame build(Model model) {
        List<Sprite> sprites = new ArrayList<>();
        List<Hotspot> hotspots = new ArrayList<>();
        backdrop(sprites, model.palette(), model.split(), model.palette().dark);
        header(model, sprites);
        double top = players(model, sprites);
        double bottom = buttons(model, sprites, hotspots);
        side(sprites, model, top, bottom);
        if (model.rules() != null) {
            rules(model, sprites);
        } else if (model.result() != null && model.result().party()) {
            confetti(model, sprites);
        } else if (!model.choices().isEmpty()) {
            choices(model, sprites, hotspots);
        }
        return new Frame(sprites, hotspots);
    }

    static void backdrop(List<Sprite> sprites, Palette palette, double split, int pane) {
        sprites.add(Sprite.quad("sheet", split / 2, Theme.HEIGHT / 2, split, Theme.HEIGHT, 0, palette.field));
        sprites.add(Sprite.quad("pane", paneCenter(split), Theme.HEIGHT / 2, Theme.WIDTH - split, Theme.HEIGHT, 1, pane));
    }

    static void across(List<Sprite> sprites, Palette palette, String key, double split, double y) {
        sprites.add(Sprite.quad(key, split / 2, y, split, Theme.HAIR, 3, palette.line()));
    }

    static void look(List<Sprite> sprites, double x, double y, double width, double height, int layer, int colour) {
        sprites.add(Sprite.quad("look", x, y, width, height, layer, colour).withEffect(Sprite.Effect.SNAP));
    }

    private static void header(Model model, List<Sprite> sprites) {
        Palette palette = model.palette();
        double right = model.split() - Theme.EDGE;
        double width = right - Theme.EDGE;
        String stake = model.stake() == null ? "" : model.stake();
        Result result = model.result();
        boolean won = result != null && result.won();
        double room = width - (stake.isEmpty() ? 0 : Glyphs.width(stake, 0.48) + 0.1);
        sprites.add(Sprite.left("title", Theme.EDGE, 0.23, 6, Theme.section(won ? palette.ink() : palette.soft()) + model.title(),
                Glyphs.shrink(model.title(), room, 0.54)));
        if (!stake.isEmpty()) {
            sprites.add(Sprite.right("title-note", right, 0.23, 6, Theme.section(won ? palette.ink() : palette.accent) + stake, 0.48));
        }
        if (result != null) {
            if (won) {
                sprites.add(Sprite.quad("result", model.split() / 2, PANEL / 2, model.split(), PANEL, 2, palette.accent));
            }
            String title = Theme.section(won ? palette.ink() : Theme.WHITE) + result.title();
            sprites.add(Sprite.left("result-title", Theme.EDGE, 0.58, 6, title, Glyphs.shrink(title, width, 1.5)));
            across(sprites, palette, "head-line", model.split(), PANEL);
        } else {
            int left = Math.max(0, model.secondsLeft());
            double share = model.turnSeconds() <= 0 ? 0 : Math.min(1.0, (double) left / model.turnSeconds());
            double filled = Math.max(0.001, model.split() * share);
            int colour = left <= DANGER_SECONDS ? Theme.DANGER : model.mine() ? palette.accent : palette.dim();
            sprites.add(Sprite.quad("clock-bed", model.split() / 2, PANEL, model.split(), 0.03, 4, palette.raised()));
            sprites.add(Sprite.quad("clock", filled / 2, PANEL, filled, 0.03, 5, colour).withEffect(Sprite.Effect.GLIDE));
            sprites.add(Sprite.left("turn-time", Theme.EDGE, 0.58, 6, Theme.section(model.mine() ? Theme.WHITE : palette.soft()) + time(left), 1.7));
        }
        String status = result != null ? result.reason() : model.status();
        double scale = Math.max(0.42, Glyphs.shrink(status, width, 0.5));
        if (Glyphs.wrap(status, width, scale).size() > 1) {
            scale = 0.5;
        }
        while (Glyphs.wrap(status, width, scale).size() > 2) {
            scale *= 0.92;
        }
        List<String> lines = Glyphs.wrap(status, width, scale);
        int ink = won ? palette.ink() : result != null ? palette.soft() : model.notice() ? Theme.GOLD : model.mine() ? Theme.WHITE : palette.soft();
        for (int i = 0; i < lines.size(); i++) {
            sprites.add(Sprite.left("status" + i, Theme.EDGE, 0.96 + (i - (lines.size() - 1) / 2.0) * 0.15, 6,
                    Theme.section(ink) + lines.get(i), Glyphs.shrink(lines.get(i), width, scale)));
        }
    }

    private static void side(List<Sprite> sprites, Model model, double top, double bottom) {
        double width = model.split() - 2 * Theme.EDGE;
        List<String> texts = model.result() == null ? model.side() : model.result().gains();
        int ink = model.result() == null ? model.palette().soft() : Theme.WHITE;
        double y = top + 0.16;
        int index = 0;
        for (String text : texts) {
            for (String line : Glyphs.wrap(text, width, LINE_SCALE)) {
                if (y > bottom - 0.06) {
                    return;
                }
                if (!line.isBlank()) {
                    sprites.add(Sprite.left("side-" + index, Theme.EDGE, y, 5, Theme.section(ink) + line, LINE_SCALE));
                }
                index++;
                y += line.isBlank() ? LINE / 2 : LINE;
            }
        }
    }

    private static double players(Model model, List<Sprite> sprites) {
        Palette palette = model.palette();
        List<Player> players = model.players();
        double split = model.split();
        double end = split - Theme.EDGE;
        boolean few = players.size() <= 2;
        double height = few ? 0.42 : model.result() != null ? 0.21 : 0.23;
        double top = PANEL + 0.015;
        for (int seat = 0; seat < players.size(); seat++) {
            Player player = players.get(seat);
            String key = "player-" + seat;
            double y = top + height / 2;
            if (player.active()) {
                sprites.add(Sprite.quad(key + "-mark", split / 2, y, split, height, 2, palette.raised()));
            }
            sprites.add(Sprite.quad(key + "-seat", 0.03, y, 0.06, height, 4, player.out() ? palette.line() : player.color()));
            double left = Theme.EDGE;
            if (player.head() != null) {
                double size = few ? 0.46 : height * 1.2;
                sprites.add(Sprite.item(key + "-head", left + size / 4, y, 5, player.head(), size));
                left += size / 2 + 0.08;
            }
            double right = end;
            boolean stacked = few && !player.note().isEmpty();
            int ink = player.out() ? palette.dim() : player.active() ? Theme.WHITE : palette.soft();
            if (!player.time().isEmpty()) {
                sprites.add(Sprite.right(key + "-time", right, stacked ? y - 0.075 : y, 5, Theme.section(ink) + player.time(), 0.46));
                right -= Glyphs.width(player.time(), 0.46) + 0.06;
            }
            String note = Theme.section(player.out() ? palette.dim() : palette.soft()) + player.note();
            if (stacked) {
                sprites.add(Sprite.left(key + "-note", left, y + 0.09, 5, Glyphs.fit(note, end - left, 0.42), 0.42));
            } else if (!player.note().isEmpty()) {
                sprites.add(Sprite.right(key + "-note", right, y, 5, note, 0.42));
                right -= Glyphs.width(note, 0.42) + 0.06;
            }
            double scale = few ? 0.54 : 0.46;
            sprites.add(Sprite.left(key + "-name", left, stacked ? y - 0.075 : y, 5,
                    Theme.section(ink) + Glyphs.fit(player.name(), right - left, scale), scale));
            top += height;
            across(sprites, palette, key + "-line", split, top);
        }
        return top;
    }

    private static double buttons(Model model, List<Sprite> sprites, List<Hotspot> hotspots) {
        Palette palette = model.palette();
        List<Button> buttons = model.buttons();
        double split = model.split();
        double top = Theme.HEIGHT - buttons.size() * BUTTON_HEIGHT;
        for (int index = 0; index < buttons.size(); index++) {
            Button button = buttons.get(index);
            double y = top + (index + 0.5) * BUTTON_HEIGHT;
            boolean danger = button.id() == Hotspot.RESIGN;
            boolean over = button.enabled() && model.hover() == button.id();
            boolean filled = button.main() && button.enabled();
            across(sprites, palette, "button-line" + button.id(), split, y - BUTTON_HEIGHT / 2);
            if (filled) {
                sprites.add(Sprite.quad("button" + button.id(), split / 2, y, split, BUTTON_HEIGHT, 4, palette.accent));
            }
            if (over) {
                look(sprites, split / 2, y, split, BUTTON_HEIGHT, 6, danger ? Theme.DANGER : Theme.WHITE);
            }
            int ink = !button.enabled() ? palette.dim() : filled || over && !danger ? palette.ink() : Theme.WHITE;
            sprites.add(Sprite.left("button-label" + button.id(), Theme.EDGE, y, 7, Theme.section(ink) + button.label(),
                    Glyphs.shrink(button.label(), split - 2 * Theme.EDGE, 0.54)));
            if (button.enabled()) {
                hotspots.add(new Hotspot(button.id(), 0, y - BUTTON_HEIGHT / 2, split, BUTTON_HEIGHT));
            }
        }
        return top;
    }

    private static void confetti(Model model, List<Sprite> sprites) {
        double width = Theme.WIDTH - model.split();
        Random random = new Random(7);
        for (int piece = 0; piece < CONFETTI; piece++) {
            double across = model.split() + 0.1 + (width - 0.2) * (piece + random.nextDouble()) / CONFETTI;
            double down = Theme.HEIGHT * (0.06 + 0.9 * random.nextDouble());
            sprites.add(Sprite.quad("confetti-" + piece, across, down, 0.03, 0.06, OVERLAY_LAYER + 2,
                    CONFETTI_COLOURS[piece % CONFETTI_COLOURS.length]).withRoll(random.nextInt(180))
                    .withEffect(Sprite.Effect.DROP, random.nextInt(12)));
        }
    }

    private static void rules(Model model, List<Sprite> sprites) {
        Rules rules = model.rules();
        double left = model.split() + 0.3;
        double width = Theme.WIDTH - 0.3 - left;
        sprites.add(Sprite.quad("rules", paneCenter(model.split()), Theme.HEIGHT / 2, Theme.WIDTH - model.split(), Theme.HEIGHT,
                OVERLAY_LAYER, model.palette().deep()));
        String title = Theme.section(Theme.WHITE) + rules.title();
        sprites.add(Sprite.left("rules-title", left, 0.42, OVERLAY_LAYER + 2, title, Glyphs.shrink(title, width, 1.4)));
        numbered(sprites, model.palette(), rules.lines(), left, 0.9, width, Theme.HEIGHT - 0.2, OVERLAY_LAYER + 2, 0.54);
    }

    static void numbered(List<Sprite> sprites, Palette palette, List<String> texts, double left, double top, double width, double bottom,
                         int layer, double scale) {
        double indent = 0.24;
        double gap = 0.07;
        List<List<String>> wrapped = new ArrayList<>();
        int count = 0;
        for (String text : texts) {
            List<String> lines = Glyphs.wrap(text, width - indent, scale);
            wrapped.add(lines);
            count += lines.size();
        }
        double step = Math.min(scale * 0.32, (bottom - top - texts.size() * gap) / Math.max(1, count));
        double y = top;
        for (int number = 0; number < wrapped.size(); number++) {
            sprites.add(Sprite.left("rules-n" + number, left, y, layer, Theme.section(palette.accent) + (number + 1), scale));
            int part = 0;
            for (String line : wrapped.get(number)) {
                sprites.add(Sprite.left("rules-" + number + "-" + part++, left + indent, y, layer,
                        Theme.section(Theme.WHITE) + line, scale));
                y += step;
            }
            y += gap;
        }
    }

    private static void choices(Model model, List<Sprite> sprites, List<Hotspot> hotspots) {
        List<String> glyphs = model.choices();
        double tile = 0.64;
        double x = paneCenter(model.split());
        double y = Theme.HEIGHT / 2;
        int layer = OVERLAY_LAYER;
        double width = glyphs.size() * tile;
        sprites.add(Sprite.quad("choice", x, y, width + 0.1, tile + 0.1, layer, model.palette().ink()));
        for (int index = 0; index < glyphs.size(); index++) {
            int id = Hotspot.CHOICE - index;
            double cx = x - width / 2 + (index + 0.5) * tile;
            boolean over = model.hover() == id;
            if (over) {
                look(sprites, cx, y, tile, tile, layer + 2, Theme.WHITE);
            }
            for (Sprite part : Boards.figure("choice-glyph" + index, cx, y, glyphs.get(index), tile * 0.7, over ? model.palette().ink() : Theme.WHITE)) {
                sprites.add(part.withLayer(part.layer() - 5 + layer));
            }
            hotspots.add(new Hotspot(id, cx - tile / 2, y - tile / 2, tile, tile));
        }
    }

    public static String time(int seconds) {
        int safe = Math.max(0, seconds);
        return safe / 60 + ":" + (safe % 60 < 10 ? "0" : "") + safe % 60;
    }
}
