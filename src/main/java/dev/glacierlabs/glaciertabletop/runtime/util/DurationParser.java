package dev.glacierlabs.glaciertabletop.runtime.util;

import java.util.Locale;
import java.util.OptionalLong;

public final class DurationParser {
    private DurationParser() {
    }

    public static int seconds(Object value, int fallback) {
        if (value instanceof Number) {
            double numeric = ((Number) value).doubleValue();
            return numeric > Integer.MAX_VALUE ? fallback : Math.max(0, (int) numeric);
        }
        if (value == null) {
            return fallback;
        }
        String text = value.toString().trim();
        if (text.matches("\\d+")) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException overflow) {
                return fallback;
            }
        }
        OptionalLong millis = parseMilliseconds(text);
        if (!millis.isPresent()) {
            return fallback;
        }
        long valueMillis = millis.getAsLong();
        long roundedSeconds = valueMillis / 1_000L + (valueMillis % 1_000L == 0 ? 0 : 1);
        return (int) Math.min(Integer.MAX_VALUE, roundedSeconds);
    }

    public static long millis(Object value, long fallback) {
        if (value instanceof Number) {
            return Math.max(0L, ((Number) value).longValue());
        }
        if (value == null) {
            return fallback;
        }
        String text = value.toString().trim();
        if (text.matches("\\d+")) {
            return parseMilliseconds(text + "s").orElse(fallback);
        }
        return parseMilliseconds(text).orElse(fallback);
    }

    public static long milliseconds(String input) {
        return parseMilliseconds(input).orElse(0L);
    }

    public static OptionalLong parseMilliseconds(String input) {
        if (input == null || input.trim().isEmpty()) {
            return OptionalLong.empty();
        }

        String value = input.trim().toLowerCase(Locale.ROOT);
        long multiplier = 1L;
        if (value.endsWith("ms")) {
            value = value.substring(0, value.length() - 2);
        } else if (value.endsWith("s")) {
            value = value.substring(0, value.length() - 1);
            multiplier = 1_000L;
        } else if (value.endsWith("m")) {
            value = value.substring(0, value.length() - 1);
            multiplier = 60_000L;
        } else if (value.endsWith("h")) {
            value = value.substring(0, value.length() - 1);
            multiplier = 3_600_000L;
        } else if (value.endsWith("d")) {
            value = value.substring(0, value.length() - 1);
            multiplier = 86_400_000L;
        }

        try {
            long amount = Long.parseLong(value.trim());
            if (amount < 0L) {
                return OptionalLong.empty();
            }
            return OptionalLong.of(Math.multiplyExact(amount, multiplier));
        } catch (ArithmeticException | NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }
}
