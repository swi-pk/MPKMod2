package io.github.kurrycat.mpkmod.compatibility.MCClasses;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class RunAndWaitTest {
    /** Plays ticks given as "keys:G|A" (on ground or airborne at the end of the tick, J in keys = jump held). */
    private static Player play(String... ticks) {
        // Starts in the air, so the first ground tick is a landing
        Player prev = new Player().setKeyInput(new Player.KeyInput()).setOnGround(false);
        for (String tick : ticks) {
            String[] parts = tick.split(":", -1);
            String keys = parts[0];
            Player p = new Player()
                    .setKeyInput(new Player.KeyInput(keys.contains("W"), keys.contains("A"), keys.contains("S"),
                            keys.contains("D"), false, keys.contains("N"), keys.contains("J")))
                    .setOnGround(parts[1].equals("G"));
            p.updateRunAndWait(prev);
            prev = p;
        }
        return prev;
    }

    @Test
    void runtimeCountsGroundTicksAfterTheLandingTick() {
        // Landing tick, 3 run ticks, then the jump tick leaves the ground
        Player p = play("W:A", "W:G", "W:G", "W:G", "W:G", "WJ:A");
        assertEquals(3, p.getRuntime());
    }

    @Test
    void runtimeCountsUpWhileRunning() {
        assertEquals(2, play("W:G", "W:G", "W:G").getRuntime());
    }

    @Test
    void runtimeStaysAfterStoppingOrJumping() {
        assertEquals(2, play("W:G", "W:G", "W:G", ":G", ":G").getRuntime());
        assertEquals(2, play("W:G", "W:G", "W:G", "WJ:A", "W:A", "W:A").getRuntime());
    }

    @Test
    void runtimeRestartsOnTheNextRun() {
        assertEquals(1, play("W:G", "W:G", "W:G", "W:G", ":G", "W:G").getRuntime());
    }

    @Test
    void waittimeShowsOnceYouPressAKey() {
        Player waiting = play("W:A", ":G", ":G", ":G", ":G");
        assertEquals(0, waiting.getWaittime());
        // Landing tick doesn't count
        assertEquals(3, play("W:A", ":G", ":G", ":G", ":G", "W:G").getWaittime());
    }

    @Test
    void sneakingOrJumpingIsNotWaiting() {
        assertEquals(3, play("W:G", ":G", ":G", ":G", "N:G").getWaittime());
        assertEquals(1, play("W:G", "N:G", "N:G", ":G", "W:G").getWaittime());
        assertEquals(3, play("W:G", ":G", ":G", ":G", "J:A").getWaittime());
    }

    @Test
    void resetWaitsForTheNextKeyPress() {
        Player p = play("W:G", "W:G", "W:G", ":G", ":G");
        p.resetRunAndWaitFields();
        assertEquals(0, p.getRuntime());
        // Standing still after the reset doesn't count as waiting
        Player next = new Player().setKeyInput(new Player.KeyInput()).setOnGround(true);
        next.updateRunAndWait(p);
        assertEquals(0, next.waitCounter);
        assertEquals(0, next.getWaittime());
    }

    @Test
    void nothingCountsBeforeTheFirstInput() {
        Player p = play(":G", ":G", ":G", "W:G");
        assertEquals(0, p.getWaittime());
        // The first key press already counts as running
        assertEquals(1, p.getRuntime());
    }
}
