package io.github.kurrycat.mpkmod.compatibility.MCClasses;

import io.github.kurrycat.mpkmod.Main;
import io.github.kurrycat.mpkmod.gui.infovars.InfoString;
import io.github.kurrycat.mpkmod.gui.screens.LandingBlockGuiScreen;
import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.ticks.ButtonMSList;
import io.github.kurrycat.mpkmod.ticks.TimingInput;
import io.github.kurrycat.mpkmod.ticks.TimingStorage;
import io.github.kurrycat.mpkmod.util.*;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class Player {
    public static ArrayList<Player> tickHistory = new ArrayList<>();
    public static int maxSavedTicks = 100;
    @InfoString.AccessInstance
    public static Player displayInstance = new Player();

    @InfoString.Field
    public PosAndAngle lastLanding = null;
    @InfoString.Field
    public PosAndAngle lastHit = null;
    @InfoString.Field
    public PosAndAngle lastJump = null;
    @InfoString.Field
    public Blip lastBlip = null;

    public TimingInput timingInput = TimingInput.stopTick();
    public KeyInput keyInput = null;
    public ButtonMSList keyMSList = null;
    public Vector3D pos = null;
    public Vector3D lastPos = null;
    public Float trueYaw = null;
    public Float truePitch = null;
    public Vector3D motion = null;
    public boolean onGround = false;
    public Float preturn = null;
    public Float deltaYaw = null;
    public Float deltaPitch = null;
    public int[] deltaMouseX = null;
    public int[] deltaMouseY = null;
    public int airtime = 0;
    public Float last45 = null;
    public int grinds = 0;
    // Whether this attempt already had a grind
    public boolean grindStarted = false;
    public int jumpCooldown = 0;
    public boolean jumpTick = false;
    public boolean landTick = false;
    public String lastTiming = "None";
    public boolean sprinting = false;
    public BoundingBox3D boundingBox = null;
    public int sidestep = -1;
    public boolean wadStart = false;
    public boolean flying = false;
    public int runtime = 0;
    public int runCounter = 0;
    public int waittime = 0;
    public int waitCounter = 0;
    // Runtime and waittime only count once you've pressed a key
    public boolean hasInputted = false;
    // Only set by versions that support it, see attemptedMove
    public MoveInput moveInput = null;

    // Set by landing blocks in Touch mode
    public static Touch touch = null;

    /** The last hit or closest miss of a landing block in Touch mode. */
    @InfoString.Getter
    public static Touch getTouch() {
        return touch;
    }

    // Set by landing blocks in Takeoff mode
    public static Takeoff takeoff = null;

    /** The last jump from a landing block in Takeoff mode, or the last time you ran off it. */
    @InfoString.Getter
    public static Takeoff getTakeoff() {
        return takeoff;
    }

    @InfoString.Getter
    public static LandingBlock getLatestLB() {
        return LandingBlockGuiScreen.lbs.stream()
                .filter(lb -> lb.pb != null && lb.showsInOffsetLabels())
                .max(Comparator.comparing(o -> o.lastTimeOffsetSaved))
                .orElse(new LandingBlock(BoundingBox3D.ZERO));
    }

    @InfoString.Getter
    public static List<String> compressedInputHistory() {
        return getInputHistory().stream()
                .reduce(new ArrayList<Tuple<Integer, TimingInput>>(), (l, t) -> {
                    if (l.isEmpty()) {
                        l.add(new Tuple<>(1, t));
                        return l;
                    }
                    Tuple<Integer, TimingInput> last = l.get(l.size() - 1);
                    if (last.getSecond().equals(t)) last.setFirst(last.getFirst() + 1);
                    else l.add(new Tuple<>(1, t));
                    return l;
                }, (l1, l2) -> {
                    ArrayList<Tuple<Integer, TimingInput>> list = new ArrayList<>(l1);
                    list.addAll(l2);
                    return list;
                })
                .stream().map(Object::toString).collect(Collectors.toList());

    }

    public static List<TimingInput> getInputHistory() {
        return tickHistory.stream().map(p -> p.timingInput).collect(Collectors.toList());
    }

    @InfoString.Getter
    public Float getLast45() {
        return last45;
    }

    public Player constructKeyInput() {
        keyInput = Minecraft.getKeyInput();
        return this;
    }

    public Player setKeyInput(KeyInput keyInput) {
        this.keyInput = keyInput;
        return this;
    }

    public Player setKeyMSList(ButtonMSList keyMS) {
        this.keyMSList = keyMS;
        return this;
    }

    @InfoString.Getter
    public boolean isOnGround() {
        return onGround;
    }

    public Player setOnGround(boolean onGround) {
        this.onGround = onGround;
        return this;
    }

    @InfoString.Getter
    public String getFacing() {
        double yaw = getYaw();
        int xz = (int) Math.floor(Math.abs(yaw / 45));
        return Arrays.asList(0, 3, 4).contains(xz) ? "Z" : "X";
    }

    @InfoString.Getter
    public Float getYaw() {
        if (trueYaw == null) return null;
        else return MathUtil.wrapDegrees(trueYaw);
    }

    @InfoString.Getter
    public Float getTrueYaw() {
        return trueYaw;
    }

    @InfoString.Getter
    public Float getTruePitch() {
        return truePitch;
    }

    @InfoString.Getter
    public Float getPitch() {
        if (truePitch == null) return null;
        else return MathUtil.wrapDegrees(truePitch);
    }

    public Player setRotation(Float yaw, Float pitch) {
        this.trueYaw = yaw;
        this.truePitch = pitch;
        return this;
    }

    @InfoString.Getter
    public String getLastInputs() {
        return keyInput == null ? "" :
                ((keyInput.forward ? "W" : "") +
                        (keyInput.left ? "A" : "") +
                        (keyInput.back ? "S" : "") +
                        (keyInput.right ? "D" : ""));
    }

    @InfoString.Getter
    public Float getPreturn() {
        return preturn == null ? 0 : preturn;
    }

    @InfoString.Getter
    public Float getDeltaYaw() {
        return deltaYaw == null ? 0 : deltaYaw;
    }

    @InfoString.Getter
    public Float getDeltaPitch() {
        return deltaPitch == null ? 0 : deltaPitch;
    }

    @InfoString.Getter
    public Vector3D getMotion() {
        return motion;
    }

    public Player setMotion(Vector3D motion) {
        this.motion = motion;
        return this;
    }

    @InfoString.Getter
    public Vector3D getSpeed() {
        return pos.sub(lastPos);
    }

    @InfoString.Getter
    public int getAirtime() {
        return airtime;
    }

    @InfoString.Getter
    public int getTier() {
        return -(airtime - 12);
    }

    @InfoString.Getter
    public boolean isSprinting() {
        return sprinting;
    }

    public Player setSprinting(boolean sprinting) {
        this.sprinting = sprinting;
        return this;
    }

    @InfoString.Getter
    public String getLastTiming() {
        return lastTiming;
    }

    /** Ground ticks with movement keys held before the last jump, counts up while running. */
    @InfoString.Getter
    public int getRuntime() {
        return runtime;
    }

    /** Ground ticks without any keys pressed, shown once you press a key or leave the ground. */
    @InfoString.Getter
    public int getWaittime() {
        return waittime;
    }

    /** Sets runtime, waittime and grinds back to 0, the first two start counting again at the next key press. */
    public static void resetCounters() {
        Player p = getLatest();
        if (p == null) return;
        p.resetCounterFields();
        updateDisplayInstance();
    }

    void resetCounterFields() {
        runtime = runCounter = waittime = waitCounter = grinds = 0;
        hasInputted = grindStarted = false;
    }

    /** Updates runtime and waittime from the previous tick, the landing tick itself never counts. */
    void updateRunAndWait(Player prev) {
        boolean moving = keyInput.forward || keyInput.left || keyInput.back || keyInput.right;
        boolean anyInput = moving || keyInput.jump || keyInput.sneak;
        hasInputted = prev.hasInputted || anyInput;
        runtime = prev.runtime;
        waittime = prev.waittime;
        runCounter = 0;
        waitCounter = 0;
        if (!hasInputted) return;

        if (onGround && prev.onGround && moving && !keyInput.jump) {
            runCounter = prev.runCounter + 1;
            runtime = runCounter;
        }

        if (onGround && prev.onGround && !anyInput) waitCounter = prev.waitCounter + 1;
        else if (prev.waitCounter > 0) waittime = prev.waitCounter;
    }

    /** Jumps stopped by a ceiling this attempt, shown until the first normal jump of the next one. */
    @InfoString.Getter
    public int getGrinds() {
        return grinds;
    }

    /** Standing on the ground without movement keys ends the attempt. */
    void updateGrinds(Player prev, boolean stoppedByCeiling) {
        boolean moving = keyInput.forward || keyInput.left || keyInput.back || keyInput.right;
        grinds = prev.grinds;
        grindStarted = prev.grindStarted && (moving || !onGround);
        if (!jumpTick) return;

        if (stoppedByCeiling) {
            grinds = grindStarted ? grinds + 1 : 1;
            grindStarted = true;
        } else if (!grindStarted) {
            grinds = 0;
        }
    }

    @SuppressWarnings("UnusedReturnValue")
    public Player buildAndSave() {
        Player prev = getLatest();

        Player.savePlayerState(this);
        if (prev == null) {
            Player.updateDisplayInstance();
            return this;
        }
        if (prev.onGround || flying) airtime = prev.airtime;
        else airtime = prev.airtime + 1;
        if (prev.onGround && !onGround) airtime = 1;

        landTick = (!prev.onGround && onGround);

        updateRunAndWait(prev);

        jumpCooldown = prev.jumpCooldown;
        if (keyInput.jump) {
            if (jumpCooldown > 1) {
                jumpCooldown--;
            } else if (!onGround && prev.onGround) {
                jumpTick = true;
                jumpCooldown = 10;
            }
        } else {
            jumpCooldown = 0;
        }

        lastLanding = landTick ? new PosAndAngle(prev.pos, trueYaw, truePitch) : prev.lastLanding;
        lastHit = prev.landTick ? new PosAndAngle(prev.pos, trueYaw, truePitch) : prev.lastHit;
        lastJump = jumpTick ? new PosAndAngle(prev.pos, trueYaw, truePitch) : prev.lastJump;

        deltaYaw = trueYaw - prev.trueYaw;
        if (deltaYaw == 0) deltaYaw = null;
        deltaPitch = truePitch - prev.truePitch;
        if (deltaPitch == 0) deltaPitch = null;

        deltaMouseX = new int[Main.mouseMovements.size()];
        deltaMouseY = new int[Main.mouseMovements.size()];
        for (int i = 0; i < Main.mouseMovements.size(); i++) {
            deltaMouseX[i] = Main.mouseMovements.get(i).getXI();
            deltaMouseY[i] = Main.mouseMovements.get(i).getYI();
        }
        Main.mouseMovements.clear();

        timingInput = new TimingInput(
                keyInput.forward,
                keyInput.left,
                keyInput.back,
                keyInput.right,
                sprinting,
                keyInput.sneak,
                jumpTick,
                onGround
        );
        if (keyMSList != null)
            timingInput.msList.addAll(keyMSList);

        if (prev.jumpTick && !prev.keyInput.isMovingSideways() && keyInput.isMovingSideways()) {
            last45 = deltaYaw;
        }

        lastTiming = TimingStorage.match(getInputHistory());

        //Grinds
        updateGrinds(prev, pos.getY() == prev.pos.getY() && motion.getY() == (-0.08 * 0.98F));

        //Blip
        lastBlip = prev.lastBlip;
        if (onGround && !prev.onGround && pos.getY() == prev.pos.getY() && !prev.jumpTick) {
            if (lastBlip == null) lastBlip = new Blip(1, pos);
            else lastBlip = new Blip(lastBlip.chainedBlips + 1, pos);
        } else if (onGround) {
            if (lastBlip != null) lastBlip = new Blip(0, lastBlip.lastChainedBlips, lastBlip.pos);
        }

        //Sidestep
        sidestep = prev.sidestep;
        wadStart = prev.wadStart;
        if (jumpTick) {
            //noinspection AssignmentUsedAsCondition
            if (wadStart = !keyInput.isMovingSideways()) {
                if (!prev.keyInput.isMovingSideways())
                    sidestep = -1;  // None
            } else {
                sidestep = prev.keyInput.hasSwappedDirection(keyInput)
                        ? 0  // WDWA
                        : -1;  // None
            }
        } else if (wadStart && keyInput.isMovingSideways() && prev.airtime != airtime) {
            sidestep = prev.airtime;  // WAD
            wadStart = false;
        }

        Player pprev = prev.getPrevious();
        if (pprev == null) {
            Player.updateDisplayInstance();
            return this;
        }

        preturn = jumpTick ? pprev.deltaYaw : prev.preturn;

        Player.updateDisplayInstance();
        return this;
    }

    public static Player getLatest() {
        if (tickHistory.isEmpty()) return null;
        return tickHistory.get(tickHistory.size() - 1);
    }

    public static Player getBeforeLatest() {
        if (tickHistory.size() < 2) return null;
        return tickHistory.get(tickHistory.size() - 2);
    }

    public static void savePlayerState(Player player) {
        tickHistory.add(player);
        if (tickHistory.size() > maxSavedTicks)
            tickHistory.remove(0);
    }

    public static void updateDisplayInstance() {
        try {
            for (Field f : Player.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object o = f.get(getLatest());
                if (o == null) continue;

                if (o instanceof Vector3D) f.set(displayInstance, ((Vector3D) o).copy());
                else if (o instanceof Copyable) f.set(displayInstance, ((Copyable<?>) o).copy());
                else f.set(displayInstance, o);
            }
        } catch (IllegalAccessException ignored) {
        }
    }

    public Player setMoveInput(MoveInput moveInput) {
        this.moveInput = moveInput;
        return this;
    }

    /**
     * How far Minecraft tried to move you this tick on X and Z, before any block stopped you.
     * Null if unknown. Wrong on ice, in water or webs, on ladders etc., so compare it to an axis that wasn't stopped.
     */
    public Vector3D attemptedMove(Player prev) {
        if (moveInput == null || prev.moveInput == null || prev.motion == null || trueYaw == null) return null;
        double x = Math.abs(prev.motion.getX()) < 0.005 ? 0 : prev.motion.getX();
        double z = Math.abs(prev.motion.getZ()) < 0.005 ? 0 : prev.motion.getZ();
        double sin = Math.sin(Math.toRadians(trueYaw)), cos = Math.cos(Math.toRadians(trueYaw));

        if (jumpTick && sprinting) {
            x -= sin * 0.2;
            z += cos * 0.2;
        }

        // The air value is set at the end of each tick for the next one
        double accel = prev.onGround ? moveInput.groundAccel : prev.moveInput.airAccel;
        double strafe = moveInput.strafe, forward = moveInput.forward;
        double lengthSq = strafe * strafe + forward * forward;
        if (lengthSq >= 1e-4) {
            accel /= Math.max(1, Math.sqrt(lengthSq));
            x += accel * (strafe * cos - forward * sin);
            z += accel * (forward * cos + strafe * sin);
        }
        return new Vector3D(x, 0, z);
    }

    public Player getPrevious() {
        int i = tickHistory.indexOf(this);
        if (i <= 0) return null;
        return tickHistory.get(i - 1);
    }

    @InfoString.Getter
    public BoundingBox3D getBoundingBox() {
        return boundingBox;
    }

    public Player setBoundingBox(BoundingBox3D boundingBox) {
        this.boundingBox = boundingBox;
        return this;
    }

    @InfoString.Getter
    public Vector3D getPos() {
        return pos;
    }

    public Player setPos(Vector3D pos) {
        this.pos = pos;
        return this;
    }

    public BoundingBox3D getLastBoundingBox() {
        return getPrevious().getBoundingBox();
    }

    @InfoString.Getter
    public Vector3D getLastPos() {
        return lastPos;
    }

    public Player setLastPos(Vector3D lastPos) {
        this.lastPos = lastPos;
        return this;
    }

    @InfoString.Getter
    public String getLastSidestep() {
        switch (sidestep) {
            case -1: return "None";
            case 0: return "WDWA";
            case 1: return "WAD";
            default: return "WAD " + sidestep + "t";
        }
    }

    @InfoString.Getter
    public boolean isFlying() {
        return flying;
    }

    public Player setFlying(boolean flying) {
        this.flying = flying;
        return this;
    }

    @InfoString.DataClass
    public static class Blip implements FormatDecimals {
        @InfoString.Field
        public final int chainedBlips;
        @InfoString.Field
        public final int lastChainedBlips;
        @InfoString.Field
        public final Vector3D pos;

        public Blip(int chainedBlips, Vector3D pos) {
            this.chainedBlips = chainedBlips;
            this.lastChainedBlips = chainedBlips;
            this.pos = pos;
        }

        public Blip(int chainedBlips, int lastChainedBlips, Vector3D pos) {
            this.chainedBlips = chainedBlips;
            this.lastChainedBlips = lastChainedBlips;
            this.pos = pos;
        }

        public String formatDecimals(int decimals, boolean keepZeros) {
            return "[" +
                    chainedBlips + ", " +
                    lastChainedBlips + ", " +
                    pos.formatDecimals(decimals, keepZeros) +
                    "]";
        }
    }

    /** Movement keys after Minecraft's own adjustments, and how fast they accelerate you. */
    public static class MoveInput {
        public final float strafe, forward, groundAccel, airAccel;

        public MoveInput(float strafe, float forward, float groundAccel, float airAccel) {
            this.strafe = strafe;
            this.forward = forward;
            this.groundAccel = groundAccel;
            this.airAccel = airAccel;
        }
    }

    @InfoString.DataClass
    public static class Touch implements FormatDecimals {
        // Same as the offset message: the smaller of edge and depth on a hit, the gap (negative) on a miss
        @InfoString.Field
        public final double total;
        // Per direction: how far you reached over the block, or into the side you hit. Negative is a gap
        @InfoString.Field
        public final Double x;
        // Shared height with the block, not part of total on a hit
        @InfoString.Field
        public final double y;
        @InfoString.Field
        public final Double z;
        // How far the hitbox reached past the edge of the side it hit
        @InfoString.Field
        public final Double edge;
        // How far into the side you would have moved that tick
        @InfoString.Field
        public final Double depth;
        // X, Y or Z
        @InfoString.Field
        public final String side;

        public Touch(double total, Double x, double y, Double z, Double edge, Double depth, String side) {
            this.total = total;
            this.x = x;
            this.y = y;
            this.z = z;
            this.edge = edge;
            this.depth = depth;
            this.side = side;
        }

        public String formatDecimals(int decimals, boolean keepZeros) {
            return MathUtil.formatDecimals(total, decimals, keepZeros);
        }
    }

    @InfoString.DataClass
    public static class Takeoff implements FormatDecimals {
        // How much further you could have gone until the edge or a wall, negative if you ran off
        @InfoString.Field
        public final double x;
        @InfoString.Field
        public final double z;
        // Only counts edges without a wall
        @InfoString.Field
        public final double total;
        // How far the hitbox was past the edge when jumping, negative if still over the block, null if you ran off
        @InfoString.Field
        public final Double distance;

        public Takeoff(Vector3D offset, double total, Double distance) {
            this.x = offset.getX();
            this.z = offset.getZ();
            this.total = total;
            this.distance = distance;
        }

        public String formatDecimals(int decimals, boolean keepZeros) {
            return "[" +
                    MathUtil.formatDecimals(x, decimals, keepZeros) + ", " +
                    MathUtil.formatDecimals(z, decimals, keepZeros) +
                    "]";
        }
    }

    @InfoString.DataClass
    public static class PosAndAngle implements FormatDecimals {
        @InfoString.Field
        public final Vector3D pos;
        @InfoString.Field
        public final float trueYaw;
        @InfoString.Field
        public final float truePitch;
        @InfoString.Field
        public final float yaw;
        @InfoString.Field
        public final float pitch;

        public PosAndAngle(Vector3D pos, float trueYaw, float truePitch) {
            this.pos = pos;
            this.trueYaw = trueYaw;
            this.truePitch = truePitch;
            this.yaw = MathUtil.wrapDegrees(trueYaw);
            this.pitch = MathUtil.wrapDegrees(truePitch);
        }

        @Override
        public String toString() {
            return "[" + yaw + ", " + pitch + ", " + pos.toString() + "]";
        }

        @Override
        public String formatDecimals(int decimals, boolean keepZeros) {
            return "[" +
                    MathUtil.formatDecimals(yaw, decimals, keepZeros) + ", " +
                    MathUtil.formatDecimals(pitch, decimals, keepZeros) + ", " +
                    pos.formatDecimals(decimals, keepZeros) +
                    "]";
        }
    }

    public static class KeyInput {
        public boolean forward = false;
        public boolean left = false;
        public boolean back = false;
        public boolean right = false;
        public boolean sprint = false;
        public boolean sneak = false;
        public boolean jump = false;

        public KeyInput() {}

        public KeyInput(boolean forward, boolean left, boolean back, boolean right, boolean sprint, boolean sneak, boolean jump) {
            this.forward = forward;
            this.left = left;
            this.back = back;
            this.right = right;
            this.sprint = sprint;
            this.sneak = sneak;
            this.jump = jump;
        }

        public String toString() {
            return "{W:" + forward + ", A:" + left + ", S:" + back + ", D:" + right + ", N:" + sneak + ", P:" + sprint + ", J:" + jump + "}";
        }

        public Vector2D getMovementVector() {
            Vector2D vector2D = Vector2D.ZERO;
            if(this.forward) vector2D = vector2D.add(1, 0);
            if(this.back) vector2D = vector2D.add(-1, 0);
            if(this.left) vector2D = vector2D.add(0, -1);
            if(this.right) vector2D = vector2D.add(0, 1);
            return vector2D;
        }

        public boolean isMovingSideways() {
            return left ^ right;
        }

        public boolean hasSwappedDirection(KeyInput other) {
            int sidewaysMovement = getMovementVector().getYI();
            return sidewaysMovement != 0
                    && sidewaysMovement == -other.getMovementVector().getYI();
        }
    }
}
