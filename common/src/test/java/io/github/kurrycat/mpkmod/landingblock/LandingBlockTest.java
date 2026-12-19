package io.github.kurrycat.mpkmod.landingblock;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LandingBlockTest {
    private static final double DELTA = 1e-9;

    @Test
    void axisOffsetWithoutWallsIsPlainOverlap() {
        // Player 0.6 wide, 0.1 over the min edge of a block from 0 to 1
        assertEquals(0.1, LandingBlock.axisOffset(0, 1, -0.5, 0.1, 0, 0), DELTA);
        // 0.1 over the max edge
        assertEquals(0.1, LandingBlock.axisOffset(0, 1, 0.9, 1.5, 0, 0), DELTA);
        // Missed the min edge by 0.05
        assertEquals(-0.05, LandingBlock.axisOffset(0, 1, -0.65, -0.05, 0, 0), DELTA);
    }

    @Test
    void axisOffsetSubtractsAdjacentWall() {
        // Wall flush with the min edge: the whole 0.6 hitbox must be past the edge
        assertEquals(-0.5, LandingBlock.axisOffset(0, 1, -0.5, 0.1, -0.6, 0), DELTA);
        // Standing right against the wall is exactly 0
        assertEquals(0, LandingBlock.axisOffset(0, 1, 0, 0.6, -0.6, 0), DELTA);
        // Wall on the other side does not matter when this edge limits
        assertEquals(0.1, LandingBlock.axisOffset(0, 1, -0.5, 0.1, 0, -0.6), DELTA);
    }

    @Test
    void manualWallsReplaceDetectedOnes() {
        assertEquals(-0.5, LandingBlock.applyManualWall(-0.5, null, 0.6));
        // Detected with a small gap, so adding it by hand keeps that gap
        assertEquals(-0.5, LandingBlock.applyManualWall(-0.5, true, 0.6));
        assertEquals(0, LandingBlock.applyManualWall(-0.5, false, 0.6));
        assertEquals(-0.6, LandingBlock.applyManualWall(0, true, 0.6));
        // 7px left next to a pane: the wall makes standing flush against it 0 instead of 0.4375
        assertEquals(0.4375, LandingBlock.axisOffset(0.5625, 1, 0.5625, 1.1625, 0, 0), DELTA);
        assertEquals(0, LandingBlock.axisOffset(0.5625, 1, 0.5625, 1.1625, LandingBlock.applyManualWall(0, true, 0.6), 0), DELTA);
    }

    @Test
    void twoHighTogglesBackToTheSameBlock() {
        // Full block, slab, upper slab, fence, and a full block below 0
        double[][] blocks = {{5, 6}, {5, 5.5}, {5.5, 6}, {5, 6.5}, {-3, -2}};
        for (double[] y : blocks) {
            LandingBlock lb = new LandingBlock(new BoundingBox3D(new Vector3D(0, y[0], 0), new Vector3D(1, y[1], 1)));
            lb.toggleTwoHigh();
            assertEquals(y[0], lb.boundingBox.minY());
            assertEquals(Math.floor(y[0]) + 2, lb.boundingBox.maxY());
            lb.toggleTwoHigh();
            assertEquals(y[0], lb.boundingBox.minY());
            assertEquals(y[1], lb.boundingBox.maxY());
        }
    }

    @Test
    void axisOffsetIgnoresFloatingPointNoise() {
        // Flush against a wall at real coordinates, where -359.7 - 0.3 is not exactly -360
        double z = -359.7;
        double offset = LandingBlock.axisOffset(-360, -359, z - 0.3, z + 0.3, -0.6, 0);
        assertEquals(0, offset);
        assertEquals(0, LandingBlock.totalOffset(new Vector3D(0.8, 0, offset)));
    }

    @Test
    void touchingOpenEdgeIsAMiss() {
        // Right next to the block without a wall: the hitbox only touches the edge
        double x = -236.3;
        double offset = LandingBlock.axisOffset(-236, -235, x - 0.3, x + 0.3, 0, 0);
        assertTrue(offset < 0);
        assertTrue(LandingBlock.totalOffset(new Vector3D(offset, 0, 0.55712)) < 0);
    }

    @Test
    void totalOffsetCountsZeroAsLanded() {
        assertEquals(0, LandingBlock.totalOffset(new Vector3D(0.77528, 0, 0)));
        assertEquals(0.3, LandingBlock.totalOffset(new Vector3D(0.3, 0, 0.4)), DELTA);
        assertEquals(-0.1, LandingBlock.totalOffset(new Vector3D(-0.1, 0, 0.4)), DELTA);
        assertEquals(-0.5, LandingBlock.totalOffset(new Vector3D(-0.3, 0, -0.4)), DELTA);
    }

    @Test
    void totalOffsetOnLandingIsClosestEdge() {
        // Barely made on Z while deep in on X
        assertEquals(0.00294, LandingBlock.totalOffset(new Vector3D(0.79954, 0, 0.00294)), DELTA);
        // Continuous across the edge: just missed and just made are both close to 0
        assertEquals(-0.001, LandingBlock.totalOffset(new Vector3D(0.79954, 0, -0.001)), DELTA);
        assertEquals(0.001, LandingBlock.totalOffset(new Vector3D(0.79954, 0, 0.001)), DELTA);
    }

    /** Player hitbox (0.6 wide, 1.8 tall) with its min corner at x, y, z. */
    private static BoundingBox3D player(double x, double y, double z) {
        return new BoundingBox3D(new Vector3D(x, y, z), new Vector3D(x + 0.6, y + 1.8, z + 0.6));
    }

    /** Feeds a Touch block (0..1 on all axes) one hitbox per tick. Returns what was recorded each tick. */
    private static List<Double> touch(BoundingBox3D... ticks) {
        LandingBlock lb = new LandingBlock(new BoundingBox3D(new Vector3D(0, 0, 0), new Vector3D(1, 1, 1)), LandingBlock.LandingMode.TOUCH);
        List<Double> recorded = new ArrayList<>();
        BoundingBox3D last = null;
        for (BoundingBox3D bb : ticks) {
            Vector3D closest = lb.updateTouch(last, bb, () -> null);
            recorded.add(closest == null ? null : Math.round(lb.touchBestTotal * 1e6) / 1e6);
            last = bb;
        }
        return recorded;
    }

    /** Ticks beside the block on +X, one per gap, overlapping it by 0.6 on Z. */
    private static List<Double> touchX(double... gapsX) {
        BoundingBox3D[] ticks = new BoundingBox3D[gapsX.length];
        for (int i = 0; i < gapsX.length; i++) ticks[i] = player(1 - gapsX[i], 0, 0.2);
        return touch(ticks);
    }

    @Test
    void touchRecordsClosestPointOnceWhenPassing() {
        assertEquals(Arrays.asList(null, null, null, -0.03, null), touchX(-0.2, -0.1, -0.03, -0.05, -0.2));
    }

    @Test
    void touchRecordsWalkingIntoTheSideOnce() {
        assertEquals(Arrays.asList(null, 0.6, null, null, null), touchX(-0.2, 0, 0, 0, 0));
    }

    @Test
    void touchCountsANewApproachAfterMovingAway() {
        // Backing off less than 0.01 isn't a new approach, more than that is
        assertEquals(Arrays.asList(0.6, null, null, null, null, null, -0.02),
                touchX(0, 0, -0.005, -0.05, -0.04, -0.02, -0.02));
    }

    @Test
    void touchIgnoresBeingFarAway() {
        assertEquals(Arrays.asList(null, null, null), touchX(-0.5, -0.4, -0.5));
    }

    @Test
    void touchCountsHittingTheXSideBeforeZSlidesPast() {
        // Overlapping the side by 0.05 on Z, X is stopped at the side, then Z moves past the end
        assertEquals(Arrays.asList(null, 0.05), touch(player(-0.65, 0, 0.95), player(-0.6, 0, 1.25)));
    }

    @Test
    void touchCountsNearMissBetweenXAndZ() {
        // X moves in front of the block while 0.02 short on Z, then Z moves away, out of range the next tick
        assertEquals(Arrays.asList(null, null, null, -0.02),
                touch(player(-0.85, 0, -0.62), player(-0.8, 0, -0.62), player(0.2, 0, -0.9), player(0.2, 0, -0.9)));
    }

    @Test
    void touchCountsLandingOnTop() {
        assertEquals(Arrays.asList(null, 0.3), touch(player(0.7, 1.1, 0.2), player(0.7, 1, 0.2)));
    }

    /** One tick of movement ending in a hit, returns the recorded touch. */
    private static Player.Touch hit(BoundingBox3D from, BoundingBox3D to, Vector3D attempted) {
        LandingBlock lb = new LandingBlock(new BoundingBox3D(new Vector3D(0, 0, 0), new Vector3D(1, 1, 1)), LandingBlock.LandingMode.TOUCH);
        assertNotNull(lb.updateTouch(from, to, () -> attempted));
        assertEquals(Player.touch.total, lb.touchBestTotal);
        return Player.touch;
    }

    @Test
    void touchOnTheXSideUsesZBeforeItMoved() {
        // 0.05 past the edge, would have gone 0.2 into the side
        Player.Touch touch = hit(player(-0.65, 0, 0.95), player(-0.6, 0, 1.25), new Vector3D(0.25, 0, 0.3));
        assertEquals("X", touch.side);
        assertEquals(0.2, touch.x, DELTA);
        assertEquals(0.05, touch.z, DELTA);
        assertEquals(0.05, touch.edge, DELTA);
        assertEquals(0.2, touch.depth, DELTA);
        assertEquals(0.05, touch.total, DELTA);
    }

    @Test
    void touchOnTheZSideUsesXAfterItMoved() {
        // X carried you 0.08 past the edge first, but you only went 0.01 into the side
        Player.Touch touch = hit(player(1.05, 0, -0.75), player(0.92, 0, -0.6), new Vector3D(-0.13, 0, 0.16));
        assertEquals("Z", touch.side);
        assertEquals(0.08, touch.x, DELTA);
        assertEquals(0.01, touch.z, DELTA);
        assertEquals(0.08, touch.edge, DELTA);
        assertEquals(0.01, touch.depth, DELTA);
        assertEquals(0.01, touch.total, DELTA);
    }

    @Test
    void touchFallsBackToTheEdgeWhenTheMovementDoesNotFit() {
        // X moved by -0.13, not -0.05
        Player.Touch touch = hit(player(1.05, 0, -0.75), player(0.92, 0, -0.6), new Vector3D(-0.05, 0, 0.16));
        assertNull(touch.depth);
        assertNull(touch.z);
        assertEquals(0.08, touch.total, DELTA);
    }

    @Test
    void missedTouchShowsTheGapPerDirection() {
        // 0.03 short on X, 0.6 over the side on Z
        touchX(-0.2, -0.03, -0.1);
        assertEquals(-0.03, Player.touch.total, DELTA);
        assertEquals(-0.03, Player.touch.x, DELTA);
        assertEquals(0.6, Player.touch.z, DELTA);
    }

    @Test
    void touchShowsTheSharedHeight() {
        // Feet 0.02 below the top when hitting the side
        Player.Touch touch = hit(player(1.05, 1.06, 0.2), player(1, 0.98, 0.2), new Vector3D(-0.15, -0.08, 0));
        assertEquals("X", touch.side);
        assertEquals(0.02, touch.y, DELTA);
        assertEquals(0.1, touch.total, DELTA);

        // Passed 0.04 above the block, lined up on X and Z
        touch(player(0.2, 1.1, 0.2), player(0.2, 1.04, 0.2), player(0.2, 1.1, 0.2));
        assertEquals(-0.04, Player.touch.total, DELTA);
        assertEquals(-0.04, Player.touch.y, DELTA);
        assertEquals(0.6, Player.touch.x, DELTA);
        assertEquals(0.6, Player.touch.z, DELTA);
    }

    @Test
    void attemptedMoveMatchesSprintJumpSpeeds() {
        // Facing +Z, holding W
        Player.KeyInput w = new Player.KeyInput(true, false, false, false, true, false, false);
        Player.MoveInput input = new Player.MoveInput(0, 0.98F, 0.13F, 0.026F);
        Player prev = new Player().setKeyInput(w).setMotion(new Vector3D(0.004, 0, 0.1)).setOnGround(true).setMoveInput(input);
        Player ground = new Player().setKeyInput(w).setRotation(0F, 0F).setSprinting(true).setMoveInput(input);
        // Speeds below 0.005 are dropped
        assertEquals(0, ground.attemptedMove(prev).getX(), 1e-6);
        assertEquals(0.1 + 0.1274, ground.attemptedMove(prev).getZ(), 1e-6);
        ground.jumpTick = true;
        assertEquals(0.1 + 0.2 + 0.1274, ground.attemptedMove(prev).getZ(), 1e-6);
        ground.jumpTick = false;
        prev.setOnGround(false);
        assertEquals(0.1 + 0.02548, ground.attemptedMove(prev).getZ(), 1e-6);
    }

    @Test
    void touchValueIsDiagonalWhenApartOnTwoAxes() {
        assertEquals(-0.5, LandingBlock.touchValue(new Vector3D(-0.3, 1, -0.4), 0), DELTA);
    }

    @Test
    void touchValueCountsOnlyTheFaceTheStepHits() {
        assertEquals(0, LandingBlock.touchValue(new Vector3D(0, 1, 0.2), 0));
        assertEquals(Double.NEGATIVE_INFINITY, LandingBlock.touchValue(new Vector3D(0, 1, 0.2), 2));
    }

    @Test
    void axisOffsetPicksWallSideWhenItLimits() {
        // Centered slightly past the middle, but the wall on the min side is closer to failing
        assertEquals(0.45, LandingBlock.axisOffset(0, 1, 0.45, 1.05, -0.6, 0), DELTA);
    }
}
