package dev.glacierlabs.glaciertabletop.runtime.commands;

final class UsageTags {
    private UsageTags() {
    }

    static String build(CommandMessages messages, boolean playerOnly, int cooldownSeconds) {
        StringBuilder tags = new StringBuilder();
        if (playerOnly) {
            tags.append(messages.get("messages.usage.tag.player", " &#647F9C[&#A0B4C8Player&#647F9C]"));
        }
        if (cooldownSeconds > 0) {
            tags.append(messages.get("messages.usage.tag.cooldown", " &#647F9C[{seconds}s]")
                    .replace("{seconds}", String.valueOf(cooldownSeconds))
                    .replace("%seconds%", String.valueOf(cooldownSeconds)));
        }
        return tags.toString();
    }
}
