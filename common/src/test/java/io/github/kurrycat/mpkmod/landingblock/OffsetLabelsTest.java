package io.github.kurrycat.mpkmod.landingblock;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.gui.screens.LandingBlockGuiScreen;
import io.github.kurrycat.mpkmod.settings.Settings;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class OffsetLabelsTest {
    private static LandingBlock add(LandingBlock.LandingMode mode, long time) {
        LandingBlock lb = new LandingBlock(new BoundingBox3D(new Vector3D(time, 0, 0), new Vector3D(time + 1, 1, 1)), mode);
        lb.pb = new Vector3D(0.1, 0, 0.1);
        lb.lastTimeOffsetSaved = time;
        LandingBlockGuiScreen.lbs.add(lb);
        return lb;
    }

    @AfterEach
    void reset() {
        LandingBlockGuiScreen.lbs.clear();
        Settings.touchInOffsetLabels.setValue(Settings.touchInOffsetLabels.getDefaultValue());
        Settings.takeoffInOffsetLabels.setValue(Settings.takeoffInOffsetLabels.getDefaultValue());
    }

    @Test
    void touchAndTakeoffOnlyShowInTheOffsetLabelsWhenTurnedOn() {
        LandingBlock land = add(LandingBlock.LandingMode.LAND, 1);
        LandingBlock takeoff = add(LandingBlock.LandingMode.TAKEOFF, 2);
        LandingBlock touch = add(LandingBlock.LandingMode.TOUCH, 3);

        assertSame(land, Player.getLatestLB());
        Settings.takeoffInOffsetLabels.setValue(true);
        assertSame(takeoff, Player.getLatestLB());
        Settings.touchInOffsetLabels.setValue(true);
        assertSame(touch, Player.getLatestLB());
    }

    @Test
    void offsetLabelsStayEmptyWithOnlyTouchBlocks() {
        add(LandingBlock.LandingMode.TOUCH, 1);
        assertNull(Player.getLatestLB().pb);
    }
}
