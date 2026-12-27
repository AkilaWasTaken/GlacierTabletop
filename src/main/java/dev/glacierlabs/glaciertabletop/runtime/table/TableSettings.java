package dev.glacierlabs.glaciertabletop.runtime.table;

public record TableSettings(long tableExpiry, long inviteExpiry, boolean safe, long combatWait) {
}
