package dev.glacierlabs.glaciertabletop.runtime.util;

import dev.glacierlabs.glaciertabletop.runtime.config.YamlFile;
import dev.glacierlabs.glaciertabletop.runtime.platform.Platform;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.function.Predicate;

public final class ModuleText {
    private static final Pattern PLURAL = Pattern.compile("\\{([a-z0-9-]+)\\|([^|{}]*)\\|([^|{}]*)}");
    private final FileConfiguration messages;
    private final TextRenderer renderer;

    public ModuleText(YamlFile messages, TextRenderer renderer) {
        this(messages.get(), renderer);
    }

    public ModuleText(FileConfiguration messages, TextRenderer renderer) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
    }

    public TextRenderer renderer() {
        return renderer;
    }

    public String raw(String key, String... values) {
        String template = messages.getString("messages." + key);
        return fill(template == null ? "" : template, values);
    }

    public List<String> list(String key, String... values) {
        String path = "messages." + key;
        if (!messages.isList(path)) {
            String single = messages.getString(path);
            return single == null || single.isEmpty()
                    ? Collections.emptyList() : Collections.singletonList(fill(single, values));
        }
        List<String> filled = new ArrayList<>();
        for (String line : messages.getStringList(path)) {
            filled.add(fill(line, values));
        }
        return filled;
    }

    public String color(String key, String... values) {
        return renderer.color(raw(key, values));
    }

    public String render(Player viewer, String raw) {
        return viewer == null ? renderer.color(raw) : renderer.render(viewer, raw);
    }

    public void send(CommandSender sender, String key, String... values) {
        sendRaw(sender, raw(key, values));
    }

    public void sendRaw(CommandSender sender, String line) {
        if (sender == null || line == null || line.isEmpty()) {
            return;
        }
        if (sender instanceof Player) {
            Player player = (Player) sender;
            Platform.runFor(player, () -> player.sendMessage(renderer.render(player, line)));
        } else {
            sender.sendMessage(renderer.color(line));
        }
    }

    public void broadcast(Collection<? extends Player> players, String key, String... values) {
        List<String> lines = list(key, values);
        if (lines.isEmpty()) {
            return;
        }
        for (Player player : players) {
            for (String line : lines) {
                sendRaw(player, line);
            }
        }
    }

    public void broadcastAll(String key, String... values) {
        broadcastAll(player -> true, key, values);
    }

    public void broadcastAll(Predicate<? super Player> include, String key, String... values) {
        List<Player> players = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (include.test(player)) {
                players.add(player);
            }
        }
        broadcast(players, key, values);
        List<String> lines = list(key, values);
        for (String line : lines) {
            Bukkit.getConsoleSender().sendMessage(renderer.color(line));
        }
    }

    public static String fill(String template, String... values) {
        String result = plurals(template == null ? "" : template, values);
        for (int index = 0; index + 1 < values.length; index += 2) {
            result = result.replace(values[index], values[index + 1] == null ? "" : values[index + 1]);
        }
        return result;
    }

    private static String plurals(String template, String... values) {
        if (template.indexOf('|') < 0) {
            return template;
        }
        Matcher matcher = PLURAL.matcher(template);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String value = null;
            String key = "{" + matcher.group(1) + "}";
            for (int index = 0; index + 1 < values.length; index += 2) {
                if (key.equals(values[index])) {
                    value = values[index + 1];
                }
            }
            String word = value == null ? matcher.group(0) : isOne(value) ? matcher.group(2) : matcher.group(3);
            matcher.appendReplacement(out, Matcher.quoteReplacement(word));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static boolean isOne(String value) {
        String digits = LegacyColors.strip(value).replace(",", "").trim();
        return digits.equals("1");
    }
}
