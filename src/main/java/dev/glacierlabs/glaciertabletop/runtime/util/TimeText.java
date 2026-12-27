package dev.glacierlabs.glaciertabletop.runtime.util;

import java.util.Locale;

public final class TimeText {
    public static final String DEFAULT_PATTERN = "yyyy-MM-dd HH:mm";

    private static volatile java.time.format.DateTimeFormatter dates = formatter(DEFAULT_PATTERN, "");
    private static volatile java.time.ZoneId zone = java.time.ZoneId.systemDefault();

    private TimeText() {
    }

    public static void configure(String pattern, String zoneName) {
        dates = formatter(pattern, zoneName);
        TimeText.zone = dates.getZone();
    }

    public static java.time.ZoneId zone() {
        return zone;
    }

    public static String date(long epochMillis) {
        return dates.format(java.time.Instant.ofEpochMilli(epochMillis));
    }

    private static java.time.format.DateTimeFormatter formatter(String pattern, String zone) {
        java.time.ZoneId id = java.time.ZoneId.systemDefault();
        if (zone != null && !zone.trim().isEmpty()) {
            try {
                id = java.time.ZoneId.of(zone.trim());
            } catch (java.time.DateTimeException invalid) {
            }
        }
        try {
            return java.time.format.DateTimeFormatter.ofPattern(pattern == null || pattern.trim().isEmpty()
                    ? DEFAULT_PATTERN : pattern.trim(), Locale.ROOT).withZone(id);
        } catch (IllegalArgumentException invalid) {
            return java.time.format.DateTimeFormatter.ofPattern(DEFAULT_PATTERN, Locale.ROOT).withZone(id);
        }
    }

    public static String relative(long millis) {
        long seconds = Math.max(0L, millis) / 1000L;
        if (seconds < 60) {
            return seconds + "s";
        }
        long minutes = seconds / 60;
        if (minutes < 60) {
            return minutes + "m";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "h";
        }
        return hours / 24 + "d";
    }

    public static String duration(long millis) {
        long seconds = Math.max(0L, millis) / 1000L;
        long days = seconds / 86_400L;
        long hours = seconds / 3_600L % 24;
        long minutes = seconds / 60 % 60;
        long rest = seconds % 60;
        if (days > 0) {
            return hours == 0 ? days + "d" : days + "d " + hours + "h";
        }
        if (hours > 0) {
            return minutes == 0 ? hours + "h" : hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return rest == 0 ? minutes + "m" : minutes + "m " + rest + "s";
        }
        return rest + "s";
    }
}
