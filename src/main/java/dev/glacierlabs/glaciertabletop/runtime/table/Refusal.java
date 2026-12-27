package dev.glacierlabs.glaciertabletop.runtime.table;

import java.util.UUID;

public record Refusal(String reason, UUID player) {
    public static Refusal of(String reason) {
        return new Refusal(reason, null);
    }
}
