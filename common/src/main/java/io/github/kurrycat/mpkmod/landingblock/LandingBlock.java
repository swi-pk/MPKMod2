package io.github.kurrycat.mpkmod.landingblock;

import io.github.kurrycat.mpkmod.compatibility.API;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.WorldInteraction;
import io.github.kurrycat.mpkmod.gui.infovars.InfoString;
import io.github.kurrycat.mpkmod.settings.Settings;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector3D;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@InfoString.DataClass
public class LandingBlock {
    public static final int MAX_OFFSETS_SAVED = 500;
    private static final double EPS = 1e-7;
    private static final double PLAYER_HEIGHT = 1.8;
    private static final double PLAYER_WIDTH = 0.6;
    public LandingMode landingMode = LandingMode.LAND;
    @InfoString.Field
    public BoundingBox3D boundingBox;
    // Unchecked in the menu: not drawn and not measured
    public boolean enabled = true;
    public boolean highlight = false;
    // Color of this block's offset messages
    public static final Color DEFAULT_COLOR = new Color(98, 255, 74, 157);
    public Color color = DEFAULT_COLOR;

    public List<Vector3D> offsets = new ArrayList<>();
    @InfoString.Field
    public Vector3D pb = null;
    @InfoString.Field
    public Vector3D pbX = null;
    @InfoString.Field
    public Vector3D pbZ = null;
    @InfoString.Field
    public Double totalOffset = null;
    @InfoString.Field
    public Double pbTotalOffset = null;

    public long lastTimeOffsetSaved = 0;

    // How much walls next to each edge shrink the landable area, see calculateWalls
    final double[] wallAdjusts = new double[Side.values().length];
    private final boolean[] detectedWalls = new boolean[Side.values().length];
    // Set by the player, null uses the detected one
    private final Boolean[] manualWalls = new Boolean[Side.values().length];
    private boolean wallsCalculated = false;

    // Touch mode: the closest point of the current approach, see updateTouch
    private static final double TOUCH_REARM = 0.01;
    private enum TouchState {OUT, APPROACHING, RECORDED, RECEDING}
    private TouchState touchState = TouchState.OUT;
    private Vector3D touchBest = null;
    double touchBestTotal;
    private double touchLow;
    // Takeoff mode: how close the last takeoff was to an edge without a wall, see takeoffOffset
    double takeoffTotal;
    // Top before it was made 2 blocks high, for slabs and such
    private Double oneHighMaxY = null;

    public static List<LandingBlock> asLandingBlocks(List<BoundingBox3D> collisionBoundingBoxes) {
        return collisionBoundingBoxes.stream().map(LandingBlock::new).collect(Collectors.toCollection(ArrayList<LandingBlock>::new));
    }

    public LandingBlock(BoundingBox3D boundingBox) {
        this.boundingBox = boundingBox;
    }

    public LandingBlock(BoundingBox3D boundingBox, LandingMode landingMode) {
        this.boundingBox = boundingBox;
        this.landingMode = landingMode;
    }

    @InfoString.Getter
    public Vector3D getOffset() {
        if (offsets.isEmpty()) return null;
        return offsets.get(offsets.size() - 1);
    }

    public Vector3D saveOffsetIfInRange() {
        if (!enabled) {
            // Otherwise an unfinished approach would be recorded once it's enabled again
            touchState = TouchState.OUT;
            return null;
        }
        if (landingMode == LandingMode.TOUCH) {
            BoundingBox3D playerBB = landingMode.getPlayerBB();
            if (playerBB == null) return null;
            Player before = Player.getBeforeLatest();
            Vector3D closest = before == null
                    ? updateTouch(null, playerBB, () -> null)
                    : updateTouch(before.getBoundingBox(), playerBB, () -> Player.getLatest().attemptedMove(before));
            return closest == null ? null : save(closest, touchBestTotal);
        }
        if (landingMode == LandingMode.TAKEOFF) {
            List<Player> ticks = Player.tickHistory;
            int n = ticks.size();
            if (n < 4) return null;
            if (!wallsCalculated) calculateWalls();
            Vector3D takeoff = takeoffOffset(ticks.get(n - 4), ticks.get(n - 3), ticks.get(n - 2), ticks.get(n - 1));
            return takeoff == null ? null : save(takeoff, takeoffTotal);
        }

        if (!isTryingToLandOn()) return null;
        BoundingBox3D playerBB = landingMode.getPlayerBB();
        if (playerBB == null) return null;

        Vector3D offset = boundingBox.distanceTo(playerBB).mult(-1D);
        if (offset.getX() <= -0.3F || offset.getZ() <= -0.3F) return null;
        if (landingMode.usesWalls()) {
            // Landing blocks not set by the player (e.g. by a server) are calculated on first landing
            if (!wallsCalculated) calculateWalls();
            offset = applyWalls(offset, playerBB);
        }

        return save(offset, totalOffset(offset));
    }

    /** Touch and Takeoff have their own labels, so they can be kept out of the ones all modes share. */
    public boolean showsInOffsetLabels() {
        if (landingMode == LandingMode.TOUCH) return Settings.touchInOffsetLabels.getValue();
        if (landingMode == LandingMode.TAKEOFF) return Settings.takeoffInOffsetLabels.getValue();
        return true;
    }

    private Vector3D save(Vector3D offset, double total) {
        offsets.add(offset);
        while (offsets.size() > MAX_OFFSETS_SAVED)
            offsets.remove(0);

        totalOffset = total;
        if (pb == null || isBetter(totalOffset, pbTotalOffset)) {
            pb = offset;
            pbTotalOffset = totalOffset;
        }
        if (pbX == null || isBetter(offset.getX(), pbX.getX())) pbX = offset;
        if (pbZ == null || isBetter(offset.getZ(), pbZ.getZ())) pbZ = offset;

        lastTimeOffsetSaved = API.tickTime;

        return offset.copy();
    }

    /** Takeoff: the least room left without running off is best. Other modes: the most. */
    boolean isBetter(double offset, double best) {
        if (landingMode == LandingMode.TAKEOFF && offset >= 0 && best >= 0) return offset < best;
        return offset > best;
    }

    /**
     * Takeoff mode: how much further out you could have jumped. Minecraft looks for ground before moving
     * sideways, so the last ground tick only has to start over the block and may end past the edge.
     * Negative when you ran off and pressed jump one tick too late, otherwise null. Takes the last 4 ticks.
     * The offset is per axis and also counts walls, the one to the closest open edge is in takeoffTotal.
     */
    Vector3D takeoffOffset(Player first, Player second, Player third, Player latest) {
        // Both cases: the hitbox at the start of the tick that needed ground
        BoundingBox3D startBB = second.getBoundingBox();

        if (latest.jumpTick) {
            if (!isStandingOnTop(third)) return null;
            double total = totalOffset(roomToRunOff(startBB));
            // Another block held you, or there are walls on all sides
            if (total < 0 || Double.isInfinite(total)) return null;
            double distance = -totalOffset(roomToRunOff(third.getBoundingBox()));
            return recordTakeoff(startBB, total, distance);
        }

        boolean pressedJump = latest.keyInput.jump && !third.keyInput.jump;
        if (!pressedJump || third.onGround || !isStandingOnTop(second)) return null;
        // Ran off another block
        if (totalOffset(roomToRunOff(first.getBoundingBox())) < 0) return null;
        double total = totalOffset(roomToRunOff(startBB));
        return total >= 0 ? null : recordTakeoff(startBB, total, null);
    }

    private Vector3D recordTakeoff(BoundingBox3D startBB, double total, Double distance) {
        Vector3D offset = roomToWallOrEdge(startBB);
        takeoffTotal = total;
        Player.takeoff = new Player.Takeoff(offset, total, distance);
        return offset;
    }

    /** Like roomToRunOff, but walls limit you too, so right against one is 0. */
    private Vector3D roomToWallOrEdge(BoundingBox3D bb) {
        Vector3D room = roomToRunOff(bb);
        double x = Math.min(roomToWall(Side.MIN_X, bb), roomToWall(Side.MAX_X, bb));
        double z = Math.min(roomToWall(Side.MIN_Z, bb), roomToWall(Side.MAX_Z, bb));
        return new Vector3D(Math.min(room.getX(), x), 0, Math.min(room.getZ(), z));
    }

    /** Infinite without a wall on that side. */
    private double roomToWall(Side side, BoundingBox3D bb) {
        if (!hasWall(side)) return Double.POSITIVE_INFINITY;
        double min = side.xAxis ? bb.minX() : bb.minZ(), max = side.xAxis ? bb.maxX() : bb.maxZ();
        double toEdge = side == Side.MIN_X ? min - boundingBox.minX() : side == Side.MAX_X ? boundingBox.maxX() - max :
                side == Side.MIN_Z ? min - boundingBox.minZ() : boundingBox.maxZ() - max;
        // The adjustment is the wall's distance from the edge minus the hitbox width
        double room = toEdge + wallAdjusts[side.ordinal()] + (max - min);
        return room < EPS ? 0 : room;
    }

    private boolean isStandingOnTop(Player player) {
        return player.onGround && Math.abs(player.getBoundingBox().minY() - boundingBox.maxY()) < EPS;
    }

    /**
     * How far the hitbox can still move until it leaves the block, per axis. You can't run off a side with
     * a wall, so only the other side counts. Infinite when there are walls on both sides.
     */
    private Vector3D roomToRunOff(BoundingBox3D bb) {
        // Past a wall's side means you're on another block behind it, so that side still counts then
        boolean wallMinX = hasWall(Side.MIN_X) && bb.maxX() > boundingBox.minX();
        boolean wallMaxX = hasWall(Side.MAX_X) && bb.minX() < boundingBox.maxX();
        boolean wallMinZ = hasWall(Side.MIN_Z) && bb.maxZ() > boundingBox.minZ();
        boolean wallMaxZ = hasWall(Side.MAX_Z) && bb.minZ() < boundingBox.maxZ();
        return new Vector3D(
                axisOffset(wallMinX ? Double.NEGATIVE_INFINITY : boundingBox.minX(),
                        wallMaxX ? Double.POSITIVE_INFINITY : boundingBox.maxX(), bb.minX(), bb.maxX(), 0, 0),
                0,
                axisOffset(wallMinZ ? Double.NEGATIVE_INFINITY : boundingBox.minZ(),
                        wallMaxZ ? Double.POSITIVE_INFINITY : boundingBox.maxZ(), bb.minZ(), bb.maxZ(), 0, 0)
        );
    }

    /**
     * Touch mode, called every tick with the hitbox before and after the tick. Returns a hit on the tick
     * it happens, or the closest miss of each approach once the player stops getting closer, so
     * overshooting or walking past doesn't overwrite it. Otherwise null. The value is in touchBestTotal.
     * attemptedMove is only asked for on a hit and may return null.
     */
    Vector3D updateTouch(BoundingBox3D lastBB, BoundingBox3D playerBB, Supplier<Vector3D> attemptedMove) {
        if (lastBB == null) lastBB = playerBB;
        // Minecraft moves Y, then X, then Z, so check the hitbox after each step
        Vector3D afterY = overlaps(playerBB, lastBB, lastBB);
        Vector3D afterX = overlaps(playerBB, playerBB, lastBB);
        Vector3D afterZ = overlaps(playerBB, playerBB, playerBB);
        Vector3D overlaps = afterY;
        double total = touchValue(afterY, 1);
        double x = touchValue(afterX, 0), z = touchValue(afterZ, 2);
        int axis = 1;
        if (x > total) { total = x; overlaps = afterX; axis = 0; }
        if (z > total) { total = z; overlaps = afterZ; axis = 2; }

        if (total <= -0.3) {
            // Left the range right after getting closest
            boolean approaching = touchState == TouchState.APPROACHING;
            touchState = TouchState.OUT;
            return approaching ? recordMiss() : null;
        }
        boolean hit = total >= 0;

        switch (touchState) {
            case APPROACHING:
                if (hit || total > touchBestTotal) break;
                touchState = TouchState.RECORDED;
                return recordMiss();
            case RECORDED:
                // Getting closer than a recorded miss is a new approach, a recorded hit stays until moving away
                if (touchBestTotal < 0 && total > touchBestTotal + EPS) break;
                if (total < Math.min(touchBestTotal, 0) - TOUCH_REARM) {
                    touchState = TouchState.RECEDING;
                    touchLow = total;
                }
                return null;
            case RECEDING:
                if (total > touchLow + EPS) break;
                touchLow = Math.min(touchLow, total);
                return null;
            case OUT:
            default:
                break;
        }
        // Getting closer, or hit
        touchBest = overlaps;
        touchBestTotal = total;
        touchState = hit ? TouchState.RECORDED : TouchState.APPROACHING;
        if (!hit) return null;

        double edge = axis == 0 ? overlaps.getZ() : axis == 2 ? overlaps.getX() : Math.min(overlaps.getX(), overlaps.getZ());
        Double depth = axis == 1 ? null : touchDepth(axis == 0, lastBB, playerBB, attemptedMove.get());
        touchBestTotal = depth == null ? edge : Math.min(edge, depth);
        Player.touch = new Player.Touch(
                touchBestTotal,
                axis == 0 ? depth : (Double) overlaps.getX(),
                overlaps.getY(),
                axis == 2 ? depth : (Double) overlaps.getZ(),
                edge, depth, axis == 0 ? "X" : axis == 1 ? "Y" : "Z"
        );
        // The side that was hit is only touched, so use how far into it you would have moved
        if (depth != null)
            touchBest = new Vector3D(axis == 0 ? depth : overlaps.getX(), overlaps.getY(), axis == 2 ? depth : overlaps.getZ());
        return touchBest;
    }

    /** Switches between the block itself and that block plus the one above it. */
    public void toggleTwoHigh() {
        double blockY = Math.floor(boundingBox.minY() + EPS);
        // Fences and walls are 1.5 high
        boolean twoHigh = boundingBox.maxY() > blockY + 1.5 + EPS;
        if (twoHigh) {
            boolean fits = oneHighMaxY != null && oneHighMaxY > boundingBox.minY() && oneHighMaxY <= blockY + 1.5 + EPS;
            boundingBox.setMaxY(fits ? oneHighMaxY : blockY + 1);
        } else {
            oneHighMaxY = boundingBox.maxY();
            boundingBox.setMaxY(blockY + 2);
        }
    }

    private Vector3D recordMiss() {
        Player.touch = new Player.Touch(touchBestTotal, touchBest.getX(), touchBest.getY(), touchBest.getZ(), null, null, null);
        return touchBest;
    }

    /** How far into the side you would have moved this tick, null if the attempted movement isn't reliable. */
    private Double touchDepth(boolean xSide, BoundingBox3D lastBB, BoundingBox3D playerBB, Vector3D attempted) {
        if (attempted == null) return null;
        double missingX = attempted.getX() - (playerBB.minX() - lastBB.minX());
        double missingZ = attempted.getZ() - (playerBB.minZ() - lastBB.minZ());
        // The axis that wasn't stopped has to match, otherwise something else moved you
        if (Math.abs(xSide ? missingZ : missingX) > 1e-4) return null;

        boolean towardsMax = xSide ? boundingBox.midX() > playerBB.midX() : boundingBox.midZ() > playerBB.midZ();
        double missing = xSide ? missingX : missingZ;
        return Math.max(0, towardsMax ? missing : -missing);
    }

    /** Overlaps with the landing block of a hitbox taking each axis from the given box. */
    private Vector3D overlaps(BoundingBox3D yBB, BoundingBox3D xBB, BoundingBox3D zBB) {
        return new Vector3D(
                overlap(boundingBox.minX(), boundingBox.maxX(), xBB.minX(), xBB.maxX()),
                overlap(boundingBox.minY(), boundingBox.maxY(), yBB.minY(), yBB.maxY()),
                overlap(boundingBox.minZ(), boundingBox.maxZ(), zBB.minZ(), zBB.maxZ())
        );
    }

    /** Positive overlap, negative gap, 0 when touching. */
    private static double overlap(double lbMin, double lbMax, double pMin, double pMax) {
        double overlap = Math.min(lbMax, pMax) - Math.max(lbMin, pMin);
        return Math.abs(overlap) < EPS ? 0 : overlap;
    }

    /**
     * Touch value of a hitbox right after Minecraft moved it along one axis (0 X, 1 Y, 2 Z).
     * Apart: the distance to the block (negative). Touching the face that axis hits, or inside: 0.
     * Touching another face: -Infinity, since the step that moved toward that face already counted it.
     */
    static double touchValue(Vector3D overlaps, int movedAxis) {
        double x = overlaps.getX(), y = overlaps.getY(), z = overlaps.getZ();
        if (x < 0 || y < 0 || z < 0) {
            double gapSq = 0;
            if (x < 0) gapSq += x * x;
            if (y < 0) gapSq += y * y;
            if (z < 0) gapSq += z * z;
            return -Math.sqrt(gapSq);
        }

        double moved = movedAxis == 0 ? x : movedAxis == 1 ? y : z;
        if (moved != 0 && (x == 0 || y == 0 || z == 0)) return Double.NEGATIVE_INFINITY;
        return 0;
    }

    /**
     * Finds blocks at player height next to the landing block (like a neo wall). They keep the
     * player's whole hitbox from reaching over that edge, so the offset on that side shrinks.
     * Call when the landing block is set or edited.
     */
    public void calculateWalls() {
        wallsCalculated = true;
        if (!landingMode.usesWalls()) {
            Arrays.fill(wallAdjusts, 0);
            return;
        }
        BoundingBox3D playerBB = Player.getLatest() == null ? null : Player.getLatest().getBoundingBox();
        double height = playerBB == null ? PLAYER_HEIGHT : playerBB.maxY() - playerBB.minY();
        double width = playerBB == null ? PLAYER_WIDTH : playerBB.maxX() - playerBB.minX();
        double surfaceY = boundingBox.maxY();

        for (Side side : Side.values()) {
            int i = side.ordinal();
            double detected = wallAdjust(side.xAxis, side.minSide, surfaceY, height, width);
            detectedWalls[i] = detected < 0;
            wallAdjusts[i] = applyManualWall(detected, manualWalls[i], width);
        }
    }

    static double applyManualWall(double detected, Boolean manual, double playerSize) {
        if (manual == null || manual == detected < 0) return detected;
        // A wall added by the player is right at the edge
        return manual ? -playerSize : 0;
    }

    public boolean hasWall(Side side) {
        return wallAdjusts[side.ordinal()] < 0;
    }

    /** Whether the player changed what was detected on that side. */
    public boolean isWallManual(Side side) {
        Boolean manual = manualWalls[side.ordinal()];
        return manual != null && manual != detectedWalls[side.ordinal()];
    }

    /** Adds or ignores the wall on that side, toggling back to what was detected makes it automatic again. */
    public void toggleWall(Side side) {
        boolean wall = !hasWall(side);
        manualWalls[side.ordinal()] = wall == detectedWalls[side.ordinal()] ? null : wall;
        calculateWalls();
    }

    private Vector3D applyWalls(Vector3D offset, BoundingBox3D playerBB) {
        double x = axisOffset(boundingBox.minX(), boundingBox.maxX(), playerBB.minX(), playerBB.maxX(), wallAdjusts[Side.MIN_X.ordinal()], wallAdjusts[Side.MAX_X.ordinal()]);
        double z = axisOffset(boundingBox.minZ(), boundingBox.maxZ(), playerBB.minZ(), playerBB.maxZ(), wallAdjusts[Side.MIN_Z.ordinal()], wallAdjusts[Side.MAX_Z.ordinal()]);
        return new Vector3D(x, offset.getY(), z);
    }

    /** Offset on one axis from the limiting edge; equals the plain overlap when both adjustments are 0. */
    static double axisOffset(double lbMin, double lbMax, double pMin, double pMax, double adjMin, double adjMax) {
        double fromMin = pMax - lbMin + adjMin;
        double fromMax = lbMax - pMin + adjMax;
        boolean minLimits;
        if (fromMax > Math.abs(fromMin)) minLimits = true;
        else if (fromMin > Math.abs(fromMax)) minLimits = false;
        else minLimits = fromMin >= fromMax;
        double offset = minLimits ? fromMin : fromMax;

        if (Math.abs(offset) >= EPS) return offset;
        // 0 against a wall is fully on the block; 0 at an open edge only touches it and falls
        boolean wall = (minLimits ? adjMin : adjMax) < 0;
        return wall ? 0 : -EPS;
    }

    /**
     * How much a wall next to one edge shrinks the landable area (0 or negative).
     * A wall must span the whole edge and be closer than the player's size to it.
     */
    private double wallAdjust(boolean xAxis, boolean minSide, double surfaceY, double height, double playerSize) {
        double edge = xAxis ? (minSide ? boundingBox.minX() : boundingBox.maxX())
                : (minSide ? boundingBox.minZ() : boundingBox.maxZ());
        double spanMin = xAxis ? boundingBox.minZ() : boundingBox.minX();
        double spanMax = xAxis ? boundingBox.maxZ() : boundingBox.maxX();

        int fromCol = (int) Math.floor(minSide ? edge - playerSize : edge);
        int toCol = (int) Math.floor(minSide ? edge : edge + playerSize);
        // Start one block lower for hitboxes taller than a block (fences, walls)
        int fromY = (int) Math.floor(surfaceY) - 1;
        int toY = (int) Math.floor(surfaceY + height - EPS);

        double adjust = 0;
        for (int col = fromCol; col <= toCol; col++) {
            for (int span = (int) Math.floor(spanMin); span <= (int) Math.floor(spanMax - EPS); span++) {
                for (int y = fromY; y <= toY; y++) {
                    Vector3D pos = xAxis ? new Vector3D(col, y, span) : new Vector3D(span, y, col);
                    for (BoundingBox3D box : WorldInteraction.getCollisionBoundingBoxes(pos)) {
                        if (box.maxY() <= surfaceY + EPS || box.minY() >= surfaceY + height - EPS) continue;

                        double boxSpanMin = xAxis ? box.minZ() : box.minX();
                        double boxSpanMax = xAxis ? box.maxZ() : box.maxX();
                        if (boxSpanMin > spanMin + EPS || boxSpanMax < spanMax - EPS) continue;

                        double gap = minSide ? edge - (xAxis ? box.maxX() : box.maxZ())
                                : (xAxis ? box.minX() : box.minZ()) - edge;
                        if (gap < -EPS || gap >= playerSize) continue;

                        adjust = Math.min(adjust, gap - playerSize);
                    }
                }
            }
        }
        return adjust;
    }

    public boolean isTryingToLandOn() {
        if (Player.getLatest() == null) return false;

        BoundingBox3D playerBB = Player.getLatest().getBoundingBox();
        BoundingBox3D lastPlayerBB = Player.getLatest().getLastBoundingBox();

        if (landingMode != LandingMode.ENTER)
            return playerBB.minY() <= boundingBox.maxY() && lastPlayerBB.minY() > boundingBox.maxY();
        else
            return playerBB.minY() < boundingBox.maxY() && playerBB.minY() >= boundingBox.minY() && playerBB.minY() < lastPlayerBB.minY();
    }

    /**
     * Signed distance to the landing edge: the missed axis' offset or the corner distance on a miss,
     * the closest edge (smaller axis) on a landing.
     */
    public static double totalOffset(Vector3D offset) {
        double x = offset.getX();
        double z = offset.getZ();

        // Only a negative axis is missed, so 0 (flush against a wall) still lands
        if (x < 0 && z < 0) return -offset.lengthXZ();
        return Math.min(x, z);
    }

    @Override
    public int hashCode() {
        return this.boundingBox.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof LandingBlock && this.boundingBox.equals(((LandingBlock) obj).boundingBox);
    }

    public enum Side {
        MIN_X(true, true),
        MAX_X(true, false),
        MIN_Z(false, true),
        MAX_Z(false, false);

        final boolean xAxis, minSide;

        Side(boolean xAxis, boolean minSide) {
            this.xAxis = xAxis;
            this.minSide = minSide;
        }
    }

    public enum LandingMode {
        LAND("Land"),
        HIT("Hit"),
        Z_NEO("Z Neo"),
        ENTER("Enter"),
        // New modes go last, since servers send them by index
        TOUCH("Touch"),
        TAKEOFF("Takeoff");

        public final String displayString;

        LandingMode(String displayString) {
            this.displayString = displayString;
        }

        public BoundingBox3D getPlayerBB() {
            if (Player.getLatest() == null) return null;

            switch (this) {
                case Z_NEO:
                    // X from the tick before landing, Z from the tick before that
                    if (Player.getBeforeLatest() == null) return null;
                    BoundingBox3D xBB = Player.getLatest().getLastBoundingBox();
                    BoundingBox3D zBB = Player.getBeforeLatest().getLastBoundingBox();
                    if (xBB == null || zBB == null) return null;
                    return new BoundingBox3D(
                            new Vector3D(xBB.minX(), xBB.minY(), zBB.minZ()),
                            new Vector3D(xBB.maxX(), xBB.maxY(), zBB.maxZ())
                    );
                case HIT:
                case ENTER:
                case TOUCH:
                case TAKEOFF:
                    return Player.getLatest().getBoundingBox();
                case LAND:
                default:
                    return Player.getLatest().getLastBoundingBox();
            }
        }

        /** Whether walls next to the block matter: landing needs the whole hitbox on it, Takeoff can't run off there. */
        public boolean usesWalls() {
            return this == LAND || this == HIT || this == Z_NEO || this == TAKEOFF;
        }

        public LandingMode getNext() {
            return LandingMode.values()[(Arrays.asList(LandingMode.values()).indexOf(this) + 1) % LandingMode.values().length];
        }


        @Override
        public String toString() {
            return displayString;
        }
    }
}
