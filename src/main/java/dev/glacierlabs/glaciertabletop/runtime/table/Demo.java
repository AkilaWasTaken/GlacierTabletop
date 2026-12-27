package dev.glacierlabs.glaciertabletop.runtime.table;

import dev.glacierlabs.glaciertabletop.runtime.games.GameRules;
import dev.glacierlabs.glaciertabletop.runtime.games.Move;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

final class Demo {
    static final long STEP_MILLIS = 950;
    private static final int REST = 4;
    private static final int SEATS = 4;
    private static final String[] NAMES = {"Alex", "Steve", "Ari", "Efe"};
    private static final MatchHost NOBODY = new MatchHost() {
        @Override
        public void render() {
        }

        @Override
        public void sound(UUID player, Cue cue) {
        }

        @Override
        public void finished(MatchResultData result) {
        }

        @Override
        public long now() {
            return 0;
        }
    };

    private final String id;
    private final GameRules<?> rules;
    private final Supplier<? extends BoardView> views;
    private final Random random;
    private final Map<String, Integer> slots = new HashMap<>();
    private final int[] used = new int[Sprite.Kind.values().length];
    private BoardView view;
    private Match match;
    private Sample sample;
    private long steppedAt;
    private int rest;

    Demo(String id, GameRules<?> rules, Supplier<? extends BoardView> views) {
        this.id = id;
        this.rules = rules;
        this.views = views;
        this.random = new Random(id.hashCode());
        begin();
        sample = Sample.of(sprites(), view.sampleWidth());
    }

    synchronized Sample at(long now) {
        if (now - steppedAt >= STEP_MILLIS) {
            steppedAt = now;
            if (!play() && ++rest >= REST) {
                begin();
            }
            sample = sample.with(sprites());
        }
        return sample;
    }

    boolean finished() {
        return match.finished();
    }

    private void begin() {
        rest = 0;
        slots.clear();
        Arrays.fill(used, 0);
        view = views.get();
        List<Participant> seats = new ArrayList<>();
        for (int seat = 0; seat < Math.max(rules.minSeats(), Math.min(rules.maxSeats(), SEATS)); seat++) {
            seats.add(new Participant(new UUID(0, seat), NAMES[seat % NAMES.length]));
        }
        match = new Match("sample", id, rules, seats, 0, new MatchSettings(30, 0, false), NOBODY, random);
        int moves = 0;
        while (moves < view.sampleMoves() && play()) {
            moves++;
        }
    }

    private boolean play() {
        for (int seat = 0; seat < match.seats().size() && !match.finished(); seat++) {
            List<Move> legal = match.acting(seat) ? match.legal(seat) : List.of();
            if (legal.isEmpty()) {
                continue;
            }
            Move move = legal.get(random.nextInt(legal.size()));
            UUID player = match.seats().get(seat).id();
            if (move.from() >= 0) {
                match.click(player, move.from());
            }
            match.click(player, move.to());
            int choice = match.choices(seat).indexOf(move);
            if (choice >= 0) {
                match.choose(player, choice);
            }
            return true;
        }
        return false;
    }

    private List<Sprite> sprites() {
        List<Sprite> out = new ArrayList<>();
        for (Sprite sprite : view.sprites(new ViewContext(match, -1, ViewContext.NO_HOVER))) {
            if (sprite.x() > view.sampleWidth()) {
                continue;
            }
            int kind = sprite.kind().ordinal();
            int slot = slots.computeIfAbsent(kind + sprite.key(), key -> used[kind]++);
            out.add(sprite.withKey("plate-" + kind + "-" + slot).withEffect(Sprite.Effect.NONE, 0));
        }
        return out;
    }
}
