package dev.glacierlabs.glaciertabletop.runtime.util;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CommandLabel {
    private static final String BOUNDARY = "(^|[^\\w:/]|[&\u00A7][0-9a-fk-orA-FK-OR]|&#[0-9a-fA-F]{6})/";
    private static final String END = "(?![\\w:-])";

    private static final ThreadLocal<Pattern> RUNNING = new ThreadLocal<>();
    private static final ThreadLocal<String> TYPED = new ThreadLocal<>();
    private static final Map<String, String> PREFERRED = new ConcurrentHashMap<>();
    private static volatile Pattern preferredPattern;

    private CommandLabel() {
    }

    public static void defaultLabel(String primary, String alias) {
        String name = strip(primary);
        String label = strip(alias);
        if (!name.isEmpty() && !label.isEmpty() && PREFERRED.putIfAbsent(name, label) == null) {
            rebuild();
        }
    }

    public static void reset() {
        PREFERRED.clear();
        rebuild();
    }

    public static <T> T with(String primary, String used, Supplier<T> work) {
        String name = strip(primary);
        boolean namespaced = used != null && used.indexOf(':') >= 0;
        String typed = strip(used);
        if (!namespaced && !typed.isEmpty() && !name.isEmpty() && !typed.equals(PREFERRED.get(name))) {
            PREFERRED.put(name, typed);
            rebuild();
        }
        if (typed.isEmpty() || typed.equals(name) || RUNNING.get() != null) {
            return work.get();
        }
        RUNNING.set(Pattern.compile(BOUNDARY + Pattern.quote(name) + END, Pattern.CASE_INSENSITIVE));
        TYPED.set(typed);
        try {
            return work.get();
        } finally {
            RUNNING.remove();
            TYPED.remove();
        }
    }

    public static String localize(String text) {
        if (text == null || text.indexOf('/') < 0) {
            return text;
        }
        String result = text;
        Pattern running = RUNNING.get();
        if (running != null) {
            result = running.matcher(result).replaceAll("$1/" + Matcher.quoteReplacement(TYPED.get()));
        }
        Pattern preferred = preferredPattern;
        if (preferred == null) {
            return result;
        }
        Matcher matcher = preferred.matcher(result);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String label = PREFERRED.getOrDefault(matcher.group(2).toLowerCase(Locale.ROOT), matcher.group(2));
            matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group(1) + "/" + label));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static synchronized void rebuild() {
        StringBuilder names = new StringBuilder();
        for (Map.Entry<String, String> entry : PREFERRED.entrySet()) {
            if (!entry.getKey().equals(entry.getValue())) {
                names.append(names.length() == 0 ? "" : "|").append(Pattern.quote(entry.getKey()));
            }
        }
        preferredPattern = names.length() == 0 ? null
                : Pattern.compile(BOUNDARY + "(" + names + ")" + END, Pattern.CASE_INSENSITIVE);
    }

    private static String strip(String label) {
        if (label == null) {
            return "";
        }
        String value = label.trim().toLowerCase(Locale.ROOT);
        int namespace = value.indexOf(':');
        return namespace >= 0 ? value.substring(namespace + 1) : value;
    }
}
