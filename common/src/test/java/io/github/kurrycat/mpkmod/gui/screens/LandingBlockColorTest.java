package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LandingBlockColorTest {
    private static LandingBlock add(int x) {
        LandingBlock lb = new LandingBlock(new BoundingBox3D(new Vector3D(x, 0, 0), new Vector3D(x + 1, 1, 1)));
        LandingBlockGuiScreen.addWithNewColor(lb);
        return lb;
    }

    @AfterEach
    void clear() {
        LandingBlockGuiScreen.lbs.clear();
    }

    @Test
    void newBlocksTakeTheNextUnusedColor() {
        assertEquals(LandingBlockGuiScreen.LB_COLORS[0], add(0).color);
        assertEquals(LandingBlockGuiScreen.LB_COLORS[1], add(1).color);
    }

    @Test
    void aFreedColorIsReusedFirst() {
        add(0);
        LandingBlock second = add(1);
        add(2);
        LandingBlockGuiScreen.lbs.remove(second);
        assertEquals(LandingBlockGuiScreen.LB_COLORS[1], add(3).color);
    }

    @Test
    void allColorsTakenPicksAnyOfThem() {
        for (int i = 0; i < LandingBlockGuiScreen.LB_COLORS.length; i++) add(i);
        assertTrue(Arrays.asList(LandingBlockGuiScreen.LB_COLORS).contains(add(100).color));
    }
}
