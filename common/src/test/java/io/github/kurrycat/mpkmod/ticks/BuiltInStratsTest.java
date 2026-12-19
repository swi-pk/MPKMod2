package io.github.kurrycat.mpkmod.ticks;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.kurrycat.mpkmod.save.Serializer;
import io.github.kurrycat.mpkmod.util.input.InputVector;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class BuiltInStratsTest {
    private static HashMap<String, Timing> base, withExtra;

    @BeforeAll
    static void loadBuiltInStrats() {
        Serializer.registerSerializer();
        base = load("strats.json");
        // Same order as TimingStorage with More Timings on
        withExtra = new HashMap<>(base);
        withExtra.putAll(load("strats-extra.json"));
    }

    private static HashMap<String, Timing> load(String file) {
        HashMap<String, Timing> strats = Serializer.deserializeAny(
                BuiltInStratsTest.class.getResourceAsStream("/assets/mpkmod/strats/" + file),
                new TypeReference<HashMap<String, Timing>>() {}
        );
        assertNotNull(strats);
        return strats;
    }

    @BeforeEach
    void useMoreTimings() {
        TimingStorage.patterns = withExtra;
    }

    @Test
    void oldStratsWithoutMoreTimings() {
        TimingStorage.patterns = base;
        assertEquals("2t Mark", match("D:J", "D:A", "WD:A"));
        assertEquals("Max Pessi", match(":J", "D:A", "WD:A"));
        assertEquals("HH 2t", match("D:G", "D:G", "D:J", "WD:A"));
    }

    @Test
    void msIsAlwaysAtTheEnd() throws Exception {
        for (String file : new String[]{"strats.json", "strats-extra.json"}) {
            JsonNode strats = new ObjectMapper().readTree(BuiltInStratsTest.class.getResourceAsStream("/assets/mpkmod/strats/" + file));
            strats.fields().forEachRemaining(strat -> {
                boolean msSeen = false;
                for (Iterator<String> it = strat.getValue().get("format").fieldNames(); it.hasNext(); ) {
                    boolean isMs = it.next().endsWith("_ms");
                    assertFalse(msSeen && !isMs, strat.getKey() + " has text after the ms");
                    msSeen |= isMs;
                }
            });
        }
    }

    /** Ticks after standing still, each as "keys:G|J|A" (grounded, jumping, airborne), plus ":P" when sprinting, ":N" when sneaking (or ":PN"). */
    private static String match(String... ticks) {
        List<TimingInput> inputs = new ArrayList<>();
        inputs.add(TimingInput.stopTick());
        for (String tick : ticks) {
            String[] parts = tick.split(":", -1);
            GroundState g = parts[1].equals("G") ? GroundState.GROUNDED
                    : parts[1].equals("J") ? GroundState.JUMPING : GroundState.AIRBORNE;
            boolean sprint = parts.length > 2 && parts[2].contains("P");
            boolean sneak = parts.length > 2 && parts[2].contains("N");
            inputs.add(new TimingInput(InputVector.fromString(parts[0]), sprint, sneak, g));
        }
        return TimingStorage.match(inputs);
    }

    @Test
    void jamMark() {
        assertEquals("2t Mark", match("D:J", "D:A", "WD:A"));
    }

    @Test
    void markWithStrafeHeldBeforeJump() {
        assertEquals("1t Mark", match("D:G", "D:G", "D:J", "WD:A"));
        assertEquals("1t Mark", match("A:G", "A:J", "WA:A"));
    }

    @Test
    void markWithBackwardsWalkBeforeJump() {
        assertEquals("2t Mark", match("S:G", "S:G", "D:J", "D:A", "WD:A"));
        assertEquals("1t Mark", match("S:G", "A:J", "WA:A"));
        // Pressing the strafe key before letting go of S
        assertEquals("1t Mark", match("S:G", "SD:G", "D:G", "D:J", "WD:A"));
        assertEquals("1t Mark", match("S:G", "SA:G", "A:J", "WA:A"));
        assertEquals("Strafejam 2t", match("S:G", "D:J", "WD:A", "W:A"));
    }

    @Test
    void pessiMark() {
        // Only the strafe-only ticks before W count
        assertEquals("Max Pessi 1t Mark", match(":J", "D:A", "WD:A"));
        assertEquals("Pessi -3t 2t Mark", match(":J", ":A", ":A", "D:A", "D:A", "WD:A"));
        assertEquals("Pessi -3t 2t Mark", match(":J", ":A", ":A", "A:A", "A:A", "WA:A"));
        assertEquals("Pessi -6t 2t Mark", match(":J", ":A", ":A", ":A", ":A", ":A", "D:A", "D:A", "WD:A"));
    }

    @Test
    void pessiFmm() {
        // Jumps again on the tick after landing
        assertEquals("Pessi -3t Max FMM", match(
                ":J", ":A", ":A", "W:A", "W:A",
                "W:G",
                "W:J", "W:A:P"));
        assertEquals("Max Pessi FMM 3t", match(
                ":J", "W:A",
                "W:G",
                "W:J", "W:A", "W:A", "W:A:P"));
    }

    @Test
    void a7hhFmm() {
        // No keys until the landing tick
        String[] ticks = new String[15];
        ticks[0] = ":J";
        for (int i = 1; i <= 11; i++) ticks[i] = ":A";
        ticks[12] = "W:G";
        ticks[13] = "W:J";
        ticks[14] = "W:A:P";
        assertEquals("A7HH Max FMM", match(ticks));
    }

    @Test
    void pessiFmmWithRunIsPaneFmm() {
        assertEquals("Pane FMM 3t Run 2t", match(
                ":J", ":A", ":A", "W:A", "W:A",
                "W:G", "W:G", "W:G",
                "W:J", "W:A:P"));
    }

    @Test
    void pessiIntoMarkOnNextJump() {
        // Strafe held through the landing into the next jump
        assertEquals("Pessi -3t 2t Mark", match(
                ":J", ":A", ":A", "D:A", "D:A",
                "D:G",
                "D:J", "D:A", "WD:A"));
        assertEquals("Max Pessi 1t Mark", match(
                ":J", "A:A",
                "A:G", "A:G", "A:G",
                "A:J", "WA:A"));
    }

    @Test
    void a7hhIntoMarkOnNextJump() {
        String[] ticks = new String[17];
        ticks[0] = ":J";
        for (int i = 1; i <= 11; i++) ticks[i] = ":A";
        ticks[12] = "D:G";
        ticks[13] = "D:J";
        ticks[14] = "D:A";
        ticks[15] = "D:A";
        ticks[16] = "WD:A";
        assertEquals("A7HH 3t Mark", match(ticks));
    }

    @Test
    void pessiStaysPessiUntilW() {
        assertEquals("Pessi -2t", match(":J", ":A", "D:A", "D:A"));
    }

    @Test
    void strafejamCountsStrafeTicksFromTheJump() {
        assertEquals("Jam", match("WD:J:P"));
        assertEquals("Strafejam 1t", match("WD:J:P", "W:A:P"));
        assertEquals("Strafejam 3t", match("WA:J:P", "WA:A:P", "WA:A:P", "W:A:P"));
    }

    @Test
    void strafejamAfterMark() {
        assertEquals("Strafejam 2t", match("D:J", "WD:A", "W:A"));
        assertEquals("Strafejam 4t", match("A:J", "A:A", "WA:A", "WA:A", "W:A"));
        // Switching straight from strafe to W never held both
        String result = match("D:J", "D:A", "W:A");
        assertFalse(result != null && result.contains("Strafejam"), result);
    }

    @Test
    void strafejamWithStrafeHeldBeforeJump() {
        assertEquals("Strafejam 2t", match("D:G", "D:G", "D:J", "WD:A", "W:A"));
        assertEquals("Strafejam 1t", match("D:G", "WD:J", "W:A"));
    }

    @Test
    void walkIntoFmm() {
        assertEquals("Walk 2t Max FMM", match("W:G", "W:G", "W:J", "W:A:P"));
        assertEquals("Walk 1t FMM 3t", match("W:G", "W:J", "W:A", "W:A", "W:A:P"));
    }

    @Test
    void walkThenSprintJumpIsNotAWalkTiming() {
        String result = match("W:G", "W:G", "W:J:P", "W:A:P");
        assertFalse(result != null && result.contains("Walk"), result);
    }

    @Test
    void burstIsUnsneakingTheTickBeforeTheJump() {
        assertEquals("Burst 3t", match("W:G:N", "W:G:N", "W:G", "W:J"));
        assertEquals("Burst 2t", match("W:G:N", "W:G", "W:J"));
    }

    @Test
    void burstjamIsSneakingUntilTheJump() {
        assertEquals("Burstjam 2t", match("W:G:N", "W:G:N", "W:J"));
        assertEquals("Burstjam", match("W:G:N", "W:J"));
    }

    @Test
    void burstOnlyChecksTheTwoTicksBeforeTheJump() {
        // Walking before sneaking and changing keys don't matter, all moving ground ticks count
        assertEquals("Burst 4t", match("W:G", "W:G", "W:G:N", "W:G", "W:J"));
        assertEquals("Burst 2t", match("W:G:N", "WD:G", "WD:J"));
        assertEquals("Burstjam 2t", match("W:G", "W:G:N", "W:J"));
        // Released two ticks before the jump
        assertEquals("HH 3t", match("W:G:N", "W:G", "W:G", "W:J"));
    }

    @Test
    void burstFromCrouchingInPlace() {
        // Crouching without moving keys counts as standing still
        assertEquals("Burst", match(":G:N", "W:G", "W:J"));
        assertEquals("Burstjam", match(":G:N", "W:G:N", "W:J"));
        assertEquals("HH 2t", match(":G:N", "W:G", "W:G", "W:J"));
    }

    @Test
    void withoutSneakItIsStillHH() {
        assertEquals("HH 2t", match("W:G", "W:G", "W:J"));
    }

    @Test
    void walkThenSprintJumpIsDelayedHH() {
        // Used to tie with HH and depend on which strat was checked first
        assertEquals("Delayed HH 2t", match("W:G", "W:G", "W:J:P"));
    }

    @Test
    void reverseRex() {
        assertEquals("Reverse Rex", match(
                "SD:J", "S:A", "S:A", "S:A",
                "S:G", "S:G", "W:J"));
        assertEquals("2t Reverse Rex", match(
                "SD:J", "SD:A", "S:A", "S:A",
                "S:G", "S:G", "W:J"));
        assertEquals("3t Reverse Rex Walk 2t", match(
                "SA:J", "SA:A", "SA:A", "S:A",
                "S:G", "S:G", "S:G", "W:J"));
        // Without the strafe it stays a 3bc BWMM
        assertEquals("3bc BWMM", match("S:J", "S:A", "S:G", "S:G", "W:J"));
    }

    @Test
    void newTimingsNeedMoreTimings() {
        TimingStorage.patterns = base;
        assertEquals("Jam", match("WD:J:P", "W:A:P"));
        assertEquals("HH 2t", match("W:G", "W:G", "W:J", "W:A:P"));
        assertEquals("HH 2t", match("W:G:N", "W:G", "W:J"));
    }

    @Test
    void pressingWAndStrafeTogetherIsNotAMark() {
        String result = match(":J", ":A", "WD:A");
        assertFalse(result != null && result.contains("Mark"), result);
    }
}
