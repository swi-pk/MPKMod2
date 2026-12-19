package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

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
    void theFirstBlockUsesTheDefaultColor() {
        assertEquals(LandingBlock.DEFAULT_COLOR, add(0).color);
    }

    @Test
    void newColorsAreUnusedAndEasyToTellApart() {
        Set<Color> used = new HashSet<>();
        for (int i = 0; i < LandingBlockGuiScreen.LB_COLORS.length; i++) {
            Color color = add(i).color;
            // The first blocks look clearly different from each other, for scale: lime and mint are 185 apart
            if (i < 5) for (Color other : used) assertTrue(LandingBlockGuiScreen.colorDifference(color, other) > 250);
            assertTrue(used.add(color), "used twice");
        }
        assertEquals(LandingBlockGuiScreen.LB_COLORS[0], add(100).color);
    }

    @Test
    void aFreedColorIsReused() {
        add(0);
        LandingBlock second = add(1);
        LandingBlockGuiScreen.lbs.remove(second);
        assertEquals(second.color, add(2).color);
    }
}
