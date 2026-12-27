package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class GameRegistry {
    private static final Map<String, GameDefinition> GAMES = new ConcurrentHashMap<>();
    private static final List<Consumer<String>> REMOVED = new CopyOnWriteArrayList<>();
    private static final List<String> ORDER = new CopyOnWriteArrayList<>();

    private GameRegistry() {
    }

    public static void register(GameDefinition definition) {
        GAMES.put(definition.id(), definition);
        if (!ORDER.contains(definition.id())) {
            ORDER.add(definition.id());
        }
    }

    public static void unregister(String id) {
        if (GAMES.remove(id) != null) {
            for (Consumer<String> listener : REMOVED) {
                listener.accept(id);
            }
        }
    }

    public static Optional<GameDefinition> get(String id) {
        return Optional.ofNullable(id == null ? null : GAMES.get(id));
    }

    public static Collection<GameDefinition> all() {
        List<GameDefinition> games = new ArrayList<>();
        for (String id : ORDER) {
            GameDefinition definition = GAMES.get(id);
            if (definition != null) {
                games.add(definition);
            }
        }
        return games;
    }

    public static Runnable onRemoved(Consumer<String> listener) {
        REMOVED.add(listener);
        return () -> REMOVED.remove(listener);
    }

    static void clear() {
        GAMES.clear();
        ORDER.clear();
    }
}
