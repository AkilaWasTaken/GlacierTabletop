package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenTableTest {
    private final UUID host = UUID.randomUUID();
    private final OpenTable table = new OpenTable("t1", "chess", host, "Host", 100, 1000);

    @Test
    void hostCannotJoinTwice() {
        assertFalse(table.join(host));
        assertFalse(table.full());
    }

    @Test
    void fullTableRejects() {
        assertTrue(table.join(UUID.randomUUID()));
        assertTrue(table.full());
        assertFalse(table.join(UUID.randomUUID()));
    }

    @Test
    void expiresAfterTtl() {
        assertFalse(table.expired(1000 + 299_999, 300_000));
        assertTrue(table.expired(1000 + 300_000, 300_000));
    }
}
