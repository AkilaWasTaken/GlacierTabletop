package dev.glacierlabs.glaciertabletop.runtime.table;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvitesTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final UUID carol = UUID.randomUUID();
    private final Invites invites = new Invites(60_000);

    @Test
    void expiresAfter60s() {
        invites.invite(alice, "Alice", bob, "chess", 50, 0);
        assertTrue(invites.accept(bob, alice, 60_000).isEmpty());
    }

    @Test
    void acceptOnlyByInvited() {
        invites.invite(alice, "Alice", bob, "chess", 50, 0);
        assertTrue(invites.accept(carol, alice, 10).isEmpty());
        Invites.Invite accepted = invites.accept(bob, alice, 10).orElseThrow();
        assertEquals("chess", accepted.gameId());
        assertEquals(50, accepted.stake());
        assertTrue(invites.accept(bob, alice, 11).isEmpty());
    }

    @Test
    void newerInviteReplacesOlder() {
        invites.invite(alice, "Alice", bob, "chess", 50, 0);
        invites.invite(alice, "Alice", bob, "reversi", 0, 5_000);
        assertEquals("reversi", invites.accept(bob, alice, 5_010).orElseThrow().gameId());
    }

    @Test
    void askingAgainRightAwayIsRefused() {
        assertTrue(invites.invite(alice, "Alice", bob, "chess", 0, 0));
        assertFalse(invites.invite(alice, "Alice", bob, "reversi", 0, Invites.AGAIN_MILLIS - 1));
        assertTrue(invites.invite(alice, "Alice", carol, "chess", 0, 1));
        assertTrue(invites.invite(alice, "Alice", bob, "chess", 0, Invites.AGAIN_MILLIS));
    }

    @Test
    void denyRemoves() {
        invites.invite(alice, "Alice", bob, "chess", 0, 0);
        assertTrue(invites.deny(bob, alice));
        assertFalse(invites.deny(bob, alice));
    }

    @Test
    void latestForAcceptWithoutName() {
        invites.invite(alice, "Alice", bob, "chess", 0, 0);
        invites.invite(carol, "Carol", bob, "rps", 0, 5);
        assertEquals(carol, invites.latest(bob, 10).orElseThrow().from());
    }

    @Test
    void forgetDropsEverythingOfAPlayer() {
        invites.invite(alice, "Alice", bob, "chess", 0, 0);
        invites.forget(alice);
        assertTrue(invites.accept(bob, alice, 1).isEmpty());
    }
}
