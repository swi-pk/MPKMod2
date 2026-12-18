package io.github.kurrycat.mpkmod.compatibility.MCClasses;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class GrindTest {
    /** Plays ticks given as "keys:X" with X = G (on ground), A (airborne), J (normal jump) or C (jump stopped by a ceiling). */
    private static int grinds(String... ticks) {
        return play(new Player().setKeyInput(new Player.KeyInput()).setOnGround(true), ticks).getGrinds();
    }

    private static Player play(Player prev, String... ticks) {
        for (String tick : ticks) {
            String[] parts = tick.split(":", -1);
            String keys = parts[0], type = parts[1];
            Player p = new Player()
                    .setKeyInput(new Player.KeyInput(keys.contains("W"), keys.contains("A"), keys.contains("S"),
                            keys.contains("D"), false, false, false))
                    .setOnGround(type.equals("G"));
            p.jumpTick = type.equals("J") || type.equals("C");
            p.updateGrinds(prev, type.equals("C"));
            prev = p;
        }
        return prev;
    }

    @Test
    void countsEveryGrindOfAnAttempt() {
        assertEquals(1, grinds("W:C"));
        // Any number of ticks apart
        assertEquals(3, grinds("W:C", "W:G", "W:C", "W:G", "W:G", "W:G", "W:C"));
    }

    @Test
    void normalJumpsDuringTheAttemptKeepTheCount() {
        assertEquals(1, grinds("W:C", "W:G", "W:J", "W:A"));
        assertEquals(2, grinds("W:C", "W:G", "W:J", "W:A", "W:G", "W:C"));
    }

    @Test
    void releasingKeysInTheAirDoesNotEndTheAttempt() {
        assertEquals(2, grinds("W:C", "W:G", "W:J", ":A", "W:G", "W:C"));
    }

    @Test
    void resetStartsOverDuringAnAttempt() {
        Player p = play(new Player().setKeyInput(new Player.KeyInput()).setOnGround(true), "W:C", "W:G", "W:C");
        p.resetCounterFields();
        assertEquals(0, p.getGrinds());
        assertEquals(0, play(p, "W:G", "W:J").getGrinds());
        assertEquals(1, play(p, "W:G", "W:C").getGrinds());
    }

    @Test
    void staysVisibleUntilTheNextAttemptsFirstJump() {
        assertEquals(2, grinds("W:C", "W:G", "W:C", ":G", ":G", "W:G"));
        assertEquals(0, grinds("W:C", "W:G", "W:C", ":G", ":G", "W:G", "W:J"));
        assertEquals(1, grinds("W:C", "W:G", "W:C", ":G", ":G", "W:G", "W:C"));
    }
}
