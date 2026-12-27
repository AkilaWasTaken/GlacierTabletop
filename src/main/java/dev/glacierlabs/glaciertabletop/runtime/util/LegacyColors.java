package dev.glacierlabs.glaciertabletop.runtime.util;

import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LegacyColors {
    private static final Pattern CODES = Pattern.compile("(?i)[\u00A7&]([0-9A-FK-ORX]|#[0-9A-F]{6})");
    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private LegacyColors() {
    }

    public static String color(String input) {
        if (input == null) {
            return null;
        }

        String colored = ChatColor.translateAlternateColorCodes('&', CommandLabel.localize(input));

        Matcher matcher = HEX.matcher(colored);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String replacement = hexColor(matcher.group(1));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    public static List<String> color(List<String> input) {
        if (input == null) {
            return Collections.emptyList();
        }
        List<String> colored = new ArrayList<>(input.size());
        for (String line : input) {
            colored.add(color(line));
        }
        return colored;
    }

    public static String strip(String input) {
        return input == null ? "" : CODES.matcher(input).replaceAll("");
    }

    private static String hexColor(String hex) {
        StringBuilder color = new StringBuilder(14).append(ChatColor.COLOR_CHAR).append('x');
        for (char digit : hex.toLowerCase(Locale.ROOT).toCharArray()) {
            color.append(ChatColor.COLOR_CHAR).append(digit);
        }
        return color.toString();
    }
}
