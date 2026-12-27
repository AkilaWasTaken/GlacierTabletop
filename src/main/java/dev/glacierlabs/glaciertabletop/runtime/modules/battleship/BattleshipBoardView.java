package dev.glacierlabs.glaciertabletop.runtime.modules.battleship;

import dev.glacierlabs.glaciertabletop.runtime.games.Move;
import dev.glacierlabs.glaciertabletop.runtime.games.battleship.BattleshipRules;
import dev.glacierlabs.glaciertabletop.runtime.games.battleship.BattleshipState;
import dev.glacierlabs.glaciertabletop.runtime.table.Palette;
import dev.glacierlabs.glaciertabletop.runtime.table.Boards;
import dev.glacierlabs.glaciertabletop.runtime.table.GameView;
import dev.glacierlabs.glaciertabletop.runtime.table.Hotspot;
import dev.glacierlabs.glaciertabletop.runtime.table.Sprite;
import dev.glacierlabs.glaciertabletop.runtime.table.TableText;
import dev.glacierlabs.glaciertabletop.runtime.table.Theme;
import dev.glacierlabs.glaciertabletop.runtime.table.ViewContext;

import java.util.ArrayList;
import java.util.List;

public final class BattleshipBoardView extends GameView {
    private static final int N = BattleshipRules.SIZE;
    private static final double LEFT = 0.6;
    private static final double RIGHT = N + 1.4;
    private static final double TOP = 3.4;
    private static final double FLEET = TOP + N + 1.0;
    private static final int[] BUTTONS = {BattleshipRules.SCATTER_CELL, BattleshipRules.ROTATE_CELL,
            BattleshipRules.RESET_CELL, BattleshipRules.READY_CELL};
    private static final int WAVE = Palette.BATTLESHIP.light;
    private static final int HULL = Theme.opaque(0xD5DEE6);
    private static final int HIT = Theme.opaque(0xFF5A4D);
    private static final int WRECK = Theme.opaque(0x5B2B33);

    public BattleshipBoardView(TableText text) {
        super(text, Palette.BATTLESHIP);
    }

    @Override
    public double width() {
        return 2 * N + 2;
    }

    @Override
    public double sampleWidth() {
        return LEFT + N + 0.1;
    }

    @Override
    public int sampleMoves() {
        return 110;
    }

    @Override
    public double height() {
        return width() * TALL / WIDE;
    }

    @Override
    public List<Sprite> sprites(ViewContext context) {
        BattleshipState state = context.state();
        int seat = context.perspective();
        boolean over = context.match().finished();
        List<Sprite> out = new ArrayList<>();
        String left = context.spectator() ? text.get("sea-of", "{name}", context.name(0)) : text.get("own-grid");
        String right = context.spectator() ? text.get("sea-of", "{name}", context.name(1)) : text.get("target-grid");
        boolean aiming = state.firing() && state.turn() == seat;
        boolean aimed = state.firing() && state.turn() == 1 - seat;
        sea(out, "o", LEFT, left, aimed);
        sea(out, "t", RIGHT, right, aiming);
        int[] own = state.sea(seat, !context.spectator() || over);
        int[] rival = state.sea(1 - seat, over);
        hulls(out, state, seat, "o", LEFT, !context.spectator() || over);
        hulls(out, state, 1 - seat, "t", RIGHT, over);
        int last = state.lastShot();
        for (int cell = 0; cell < N * N; cell++) {
            double x = cell % N + 0.5;
            double y = TOP + cell / N + 0.5;
            mark(out, "o" + cell, LEFT + x, y, own[cell], last == cell && state.lastShooter() == 1 - seat);
            mark(out, "t" + cell, RIGHT + x, y, rival[cell], last == cell && state.lastShooter() == seat);
        }
        if (state.firing()) {
            fleet(out, state, seat, "of", LEFT);
            fleet(out, state, 1 - seat, "tf", RIGHT);
        } else if (context.viewer() >= 0 && !over) {
            placing(out, context, state);
        }
        return out;
    }

    private void sea(List<Sprite> out, String key, double x, String title, boolean lit) {
        double cx = x + N / 2.0;
        double cy = TOP + N / 2.0;
        out.add(Sprite.left(key + "-title", x, TOP - 0.9, 6, paint(lit ? Theme.WHITE : palette.soft(), title), 2.4));
        Boards.lines(out, key, x, TOP, N, N, 0.04, WAVE);
        for (int side = 0; side < 2; side++) {
            out.add(Sprite.quad(key + "-edge" + side, cx, TOP + side * N, N, lit ? 0.12 : 0.04, 5, lit ? Theme.WHITE : WAVE));
            out.add(Sprite.quad(key + "-side" + side, x + side * N, cy, lit ? 0.12 : 0.04, N, 5, lit ? Theme.WHITE : WAVE));
        }
    }

    private static void hulls(List<Sprite> out, BattleshipState state, int owner, String key, double left, boolean shown) {
        for (int ship = 0; ship < BattleshipRules.FLEET.length; ship++) {
            List<Integer> cells = state.cells(owner, ship);
            boolean sunk = !cells.isEmpty() && state.sunk(owner, ship);
            if (!cells.isEmpty() && (shown || sunk)) {
                int first = cells.get(0);
                out.add(hull(key + "-hull" + ship, left, first, cells.size(), cells.get(cells.size() - 1) - first >= N, 7,
                        sunk ? WRECK : HULL));
            }
        }
    }

    private static Sprite hull(String key, double left, int first, int length, boolean down, int layer, int colour) {
        double wide = down ? 1 : length;
        double tall = down ? length : 1;
        return Sprite.quad(key, left + first % N + wide / 2, TOP + first / N + tall / 2, wide - 0.2, tall - 0.2, layer, colour);
    }

    private static void mark(List<Sprite> out, String key, double x, double y, int value, boolean last) {
        if (last) {
            out.add(Sprite.quad(key + "-last", x, y, 1, 1, 6, Theme.MARKED));
        }
        if (value == BattleshipState.MISS) {
            out.add(Boards.round(key + "-miss", x, y, 0.3, 8, Theme.WHITE));
        } else if (value == BattleshipState.HIT || value == BattleshipState.SUNK) {
            List<Sprite> hit = Boards.cross(key + "-hit", x, y, 0.6, HIT);
            out.addAll(last ? Boards.with(hit, Sprite.Effect.PULSE) : hit);
        }
    }

    private static void fleet(List<Sprite> out, BattleshipState state, int owner, String key, double left) {
        double x = left;
        for (int ship = 0; ship < BattleshipRules.FLEET.length; ship++) {
            boolean sunk = state.sunk(owner, ship);
            double length = BattleshipRules.FLEET[ship] * 0.46;
            out.add(Sprite.quad(key + ship, x + length / 2, FLEET, length, 0.34, 6, sunk ? WRECK : HULL));
            x += length + 0.36;
        }
    }

    private void placing(List<Sprite> out, ViewContext context, BattleshipState state) {
        int viewer = context.viewer();
        int length = state.view(viewer).nextShip();
        if (!state.ready(viewer) && length > 0 && context.hover() >= 0 && context.hover() < N * N) {
            out.add(hull("ghost", LEFT, context.hover(), length, state.down(viewer), 8, palette.accent));
        }
        List<Move> legal = context.match().legal(viewer);
        for (int i = 0; i < BUTTONS.length; i++) {
            int id = BUTTONS[i];
            boolean on = legal.stream().anyMatch(move -> move.to() == id);
            bar(out, i, BUTTONS.length, id, label(state, viewer, id), on, context.hover() == id, id == BattleshipRules.READY_CELL);
        }
    }

    private String label(BattleshipState state, int seat, int button) {
        return switch (button) {
            case BattleshipRules.SCATTER_CELL -> text.get("scatter");
            case BattleshipRules.ROTATE_CELL -> text.get(state.down(seat) ? "rotate-down" : "rotate-across");
            case BattleshipRules.RESET_CELL -> text.get("reset");
            default -> text.get("ready");
        };
    }

    @Override
    public List<Hotspot> hotspots(ViewContext context) {
        List<Hotspot> spots = new ArrayList<>();
        int viewer = context.viewer();
        if (viewer < 0) {
            return spots;
        }
        BattleshipState state = context.state();
        double offset = state.firing() ? RIGHT : LEFT;
        for (Move move : context.match().legal(viewer)) {
            if (move.to() < N * N) {
                spots.add(Boards.cell(move.to(), offset + move.to() % N, TOP + move.to() / N));
            }
            for (int i = 0; i < BUTTONS.length; i++) {
                if (BUTTONS[i] == move.to()) {
                    spots.add(barSpot(i, BUTTONS.length, move.to()));
                }
            }
        }
        return spots;
    }

    @Override
    public String status(ViewContext context) {
        BattleshipState state = context.state();
        if (context.match().finished() || context.spectator() || state.firing()) {
            return super.status(context);
        }
        int viewer = context.viewer();
        if (state.ready(viewer)) {
            return text.get("waiting-placement", "{name}", context.name(1 - viewer));
        }
        int length = state.view(viewer).nextShip();
        return length == 0 ? text.get("all-placed") : text.get("place", "{length}", String.valueOf(length));
    }

    @Override
    protected String yourMove(ViewContext context) {
        return text.get("fire");
    }

    @Override
    public String seatNote(ViewContext context, int seat) {
        BattleshipState state = context.state();
        if (!state.firing()) {
            return text.get(state.ready(seat) ? "is-ready" : "is-placing");
        }
        int afloat = 0;
        for (int ship = 0; ship < BattleshipRules.FLEET.length; ship++) {
            afloat += state.sunk(seat, ship) ? 0 : 1;
        }
        return text.get("afloat", "{count}", String.valueOf(afloat));
    }

    @Override
    public List<String> side(ViewContext context) {
        return List.of(text.get("goal"), "", text.get("hit-again"));
    }
}
