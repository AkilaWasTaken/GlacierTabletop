package dev.glacierlabs.glaciertabletop.testsupport;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.UnsafeValues;
import org.bukkit.command.Command;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.PluginCommandYamlParser;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.java.JavaPluginLoader;
import org.bukkit.scheduler.BukkitScheduler;

import java.io.File;
import java.io.StringReader;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

public final class BukkitTestServer {
    private static List<Player> players = Collections.emptyList();
    private static volatile BukkitScheduler scheduler;
    private static final ThreadLocal<Boolean> REGION_TICK_THREAD = new ThreadLocal<>();

    private BukkitTestServer() {
    }

    public static void setPlayers(Player... onlinePlayers) {
        players = Arrays.asList(onlinePlayers);
    }

    public static void setScheduler(BukkitScheduler newScheduler) {
        scheduler = newScheduler;
    }

    public static void runAsRegionTickThread(Runnable work) {
        REGION_TICK_THREAD.set(true);
        try {
            work.run();
        } finally {
            REGION_TICK_THREAD.remove();
        }
    }

    public static JavaPlugin plugin(File dataFolder, String... commands) {
        install();
        return new TestPlugin(dataFolder, commands);
    }

    public static synchronized void install() {
        if (Bukkit.getServer() != null) {
            return;
        }
        UnsafeValues unsafe = proxy(UnsafeValues.class, (target, method, args) -> {
            if ("getDataVersion".equals(method.getName())) {
                return 3839;
            }
            if ("createPluginLifecycleEventManager".equals(method.getName())) {
                return proxy(method.getReturnType(), (manager, call, parameters) -> null);
            }
            throw unsupported(method);
        });
        ItemFactory itemFactory = proxy(ItemFactory.class, (target, method, args) -> {
            switch (method.getName()) {
                case "getItemMeta":
                    return null;
                case "equals":
                    return args != null && args.length == 2 && Objects.equals(args[0], args[1]);
                case "ensureServerConversions":
                    return args[0];
                default:
                    throw unsupported(method);
            }
        });
        PluginManager pluginManager = proxy(PluginManager.class, (target, method, args) -> {
            switch (method.getName()) {
                case "isPluginEnabled":
                    return false;
                case "registerEvents":
                    registerEvents((Listener) args[0], (Plugin) args[1]);
                    return null;
                case "callEvent":
                    Event event = (Event) args[0];
                    for (RegisteredListener listener : event.getHandlers().getRegisteredListeners()) {
                        listener.callEvent(event);
                    }
                    return null;
                default:
                    throw unsupported(method);
            }
        });
        ConsoleCommandSender console = proxy(ConsoleCommandSender.class, (target, method, args) -> {
            if ("sendMessage".equals(method.getName())) {
                return null;
            }
            throw unsupported(method);
        });
        Thread primaryThread = Thread.currentThread();
        Server server = proxy(Server.class, (target, method, args) -> {
            switch (method.getName()) {
                case "getOnlinePlayers":
                    return players;
                case "getPlayerExact":
                    return players.stream().filter(player -> player.getName().equals(args[0]))
                            .findFirst().orElse(null);
                case "getPluginManager":
                    return pluginManager;
                case "getConsoleSender":
                    return console;
                case "getUnsafe":
                    return unsafe;
                case "getItemFactory":
                    return itemFactory;
                case "getScheduler":
                    return scheduler;
                case "isPrimaryThread":
                    return Thread.currentThread() == primaryThread || Boolean.TRUE.equals(REGION_TICK_THREAD.get());
                case "getName":
                    return "BukkitTestServer";
                case "getVersion":
                case "getBukkitVersion":
                    return "test-stub";
                case "getLogger":
                    return Logger.getLogger("BukkitTestServer");
                default:
                    throw unsupported(method);
            }
        });
        try {
            Bukkit.setServer(server);
        } catch (java.util.NoSuchElementException noBuildInfo) {
            if (Bukkit.getServer() != server) {
                throw noBuildInfo;
            }
        }
    }

    private static UnsupportedOperationException unsupported(Method method) {
        return new UnsupportedOperationException("BukkitTestServer stub does not implement " + method);
    }

    private static void registerEvents(Listener listener, Plugin plugin) throws ReflectiveOperationException {
        for (Method method : listener.getClass().getDeclaredMethods()) {
            EventHandler handler = method.getAnnotation(EventHandler.class);
            if (handler == null) continue;
            method.setAccessible(true);
            Class<?> eventType = method.getParameterTypes()[0];
            HandlerList handlers = (HandlerList) eventType.getMethod("getHandlerList").invoke(null);
            handlers.register(new RegisteredListener(listener, (target, event) -> {
                if (!eventType.isInstance(event)) return;
                try {
                    method.invoke(target, event);
                } catch (InvocationTargetException failure) {
                    throw new EventException(failure.getCause());
                } catch (IllegalAccessException failure) {
                    throw new EventException(failure);
                }
            }, handler.priority(), plugin, handler.ignoreCancelled()));
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    private static final class TestPlugin extends JavaPlugin {
        private final List<Command> commands;

        private TestPlugin(File dataFolder, String[] commandNames) {
            super(new JavaPluginLoader(Bukkit.getServer()), description(commandNames), dataFolder, new File(dataFolder, "test.jar"));
            commands = PluginCommandYamlParser.parse(this);
        }

        @Override
        public PluginCommand getCommand(String name) {
            for (Command command : commands) {
                if (name.equals(command.getName())) {
                    return (PluginCommand) command;
                }
            }
            return null;
        }

        private static PluginDescriptionFile description(String[] commands) {
            StringBuilder yaml = new StringBuilder("name: GlacierTabletopTest\nversion: '1'\nmain: ")
                    .append(TestPlugin.class.getName()).append('\n');
            if (commands.length > 0) {
                yaml.append("commands:\n");
                for (String command : commands) {
                    yaml.append("  ").append(command).append(": {}\n");
                }
            }
            try {
                return new PluginDescriptionFile(new StringReader(yaml.toString()));
            } catch (InvalidDescriptionException invalid) {
                throw new AssertionError(invalid);
            }
        }
    }
}
