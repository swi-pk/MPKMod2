package io.github.kurrycat.mpkmod.landingblock;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.gui.infovars.InfoString;
import io.github.kurrycat.mpkmod.gui.infovars.InfoTree;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.ClassUtil;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class TakeoffTest {
    private static final double DELTA = 1e-9;
    /** Block from 0 to 1, running off the x = 1 edge: the hitbox leaves it at x = 1.3. */
    private final LandingBlock lb = new LandingBlock(
            new BoundingBox3D(new Vector3D(0, 0, 0), new Vector3D(1, 1, 1)), LandingBlock.LandingMode.TAKEOFF);

    private static Player tick(double x, double y, boolean onGround, boolean jump) {
        return new Player()
                .setKeyInput(new Player.KeyInput(true, false, false, false, false, false, jump))
                .setOnGround(onGround)
                .setBoundingBox(new BoundingBox3D(new Vector3D(x - 0.3, y, 0.2), new Vector3D(x + 0.3, y + 1.8, 0.8)));
    }

    private static Player jumpTick(double x, double y) {
        Player p = tick(x, y, false, true);
        p.jumpTick = true;
        return p;
    }

    @Test
    void runOneTickPastTheEdge() {
        // Landed at 1.29, ran to 1.57, jumped from there
        Vector3D offset = lb.takeoffOffset(tick(0.9, 1.2, false, false), tick(1.29, 1, true, false),
                tick(1.57, 1, true, false), jumpTick(1.9, 1.42));
        assertEquals(0.01, offset.getX(), DELTA);
        assertEquals(0.01, LandingBlock.totalOffset(offset), DELTA);
        assertEquals(0.27, Player.takeoff.distance, DELTA);
        assertEquals(0.01, Player.takeoff.x, DELTA);
        // 0.2 from the nearer Z edge to the hitbox, which is 0.6 wide
        assertEquals(0.8, Player.takeoff.z, DELTA);
        assertEquals(0.01, Player.takeoff.total, DELTA);
    }

    @Test
    void jumpingRightAfterLandingUsesThePositionInTheAir() {
        // Was over the block before the landing tick, landed past the edge
        Vector3D offset = lb.takeoffOffset(tick(0.9, 1.5, false, false), tick(1.25, 1.2, false, false),
                tick(1.5, 1, true, true), jumpTick(1.8, 1.42));
        assertEquals(0.05, offset.getX(), DELTA);
    }

    @Test
    void distanceIsNegativeWhenStillOnTheBlock() {
        lb.takeoffOffset(tick(0.5, 1, true, false), tick(0.8, 1, true, false), tick(1.1, 1, true, false), jumpTick(1.4, 1.42));
        assertEquals(-0.2, Player.takeoff.distance, DELTA);
    }

    @Test
    void runningOffShowsHowMuchTooFar() {
        Player start = tick(1.04, 1, true, false), past = tick(1.32, 1, true, false);
        Player falling = tick(1.6, 0.92, false, false);
        assertEquals(-0.02, lb.takeoffOffset(start, past, falling, tick(1.9, 0.77, false, true)).getX(), DELTA);
        assertEquals(-0.02, Player.takeoff.x, DELTA);
        assertNull(Player.takeoff.distance);
        // Without pressing jump you just walked off
        assertNull(lb.takeoffOffset(start, past, falling, tick(1.9, 0.77, false, false)));
    }

    @Test
    void ignoresJumpsFromOtherBlocks() {
        // Same height further away, and another height above the block
        assertNull(lb.takeoffOffset(tick(2.5, 1, true, false), tick(2.8, 1, true, false),
                tick(3.1, 1, true, false), jumpTick(3.4, 1.42)));
        assertNull(lb.takeoffOffset(tick(0.5, 2, true, false), tick(0.8, 2, true, false),
                tick(1.1, 2, true, false), jumpTick(1.4, 2.42)));
        // Ran off a block next to it
        assertNull(lb.takeoffOffset(tick(1.5, 1, true, false), tick(1.8, 1, true, false),
                tick(2.1, 0.92, false, false), tick(2.4, 0.77, false, true)));
    }

    @Test
    void disabledBlocksAreNotMeasured() {
        List<Player> before = new ArrayList<>(Player.tickHistory);
        Player.tickHistory.clear();
        // Same jump as runOneTickPastTheEdge
        Player.tickHistory.addAll(Arrays.asList(tick(0.9, 1.2, false, false), tick(1.29, 1, true, false),
                tick(1.57, 1, true, false), jumpTick(1.9, 1.42)));
        Player.takeoff = null;
        lb.enabled = false;
        try {
            assertNull(lb.saveOffsetIfInRange());
        } finally {
            Player.tickHistory.clear();
            Player.tickHistory.addAll(before);
        }
        assertNull(Player.takeoff);
        assertNull(lb.pb);
    }

    @Test
    void labelsAreGroupedUnderTakeoff() throws ReflectiveOperationException {
        // The class list only exists in the built jar
        Field classes = ClassUtil.class.getDeclaredField("classes");
        classes.setAccessible(true);
        Object before = classes.get(null);
        classes.set(null, new HashSet<Class<?>>(Arrays.asList(Player.class, Player.Takeoff.class)));
        InfoTree tree;
        try {
            tree = InfoString.createInfoTree();
        } finally {
            classes.set(null, before);
        }

        Player.takeoff = new Player.Takeoff(new Vector3D(0.0123456, 0, 0.5), 0.0123456, null);
        for (String name : new String[]{"x", "z", "total", "distance"})
            assertNotNull(tree.getElement(Arrays.asList("takeoff", name)), name);
        assertEquals(0.0123456, tree.getElement(Arrays.asList("takeoff", "x")).getObj());
        assertNull(tree.getElement(Arrays.asList("takeoff", "distance")).getObj());
    }

    @Test
    void leastRoomLeftIsThePb() {
        assertTrue(lb.isBetter(0.01, 0.2));
        assertFalse(lb.isBetter(0.2, 0.01));
        // Any takeoff beats running off, and a closer miss beats a further one
        assertTrue(lb.isBetter(0.2, -0.01));
        assertFalse(lb.isBetter(-0.01, 0.2));
        assertTrue(lb.isBetter(-0.01, -0.02));
        assertTrue(new LandingBlock(BoundingBox3D.ZERO).isBetter(0.2, 0.01));
    }
}
