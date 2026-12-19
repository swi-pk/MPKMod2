package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.Minecraft;
import io.github.kurrycat.mpkmod.gui.components.InputField;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.Vector2D;
import io.github.kurrycat.mpkmod.util.Vector3D;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class EdgeAdjusterTest {
    @Test
    void movesTheBoxAndItsField() {
        BoundingBox3D bb = new BoundingBox3D(new Vector3D(-248, 5, -363), new Vector3D(-247, 6, -362));
        InputField field = new InputField("-248.0", Vector2D.ZERO, 25, true);
        EdgeAdjuster.Edge minX = new EdgeAdjuster.Edge("minX", field, bb::minX, bb::setMinX);

        minX.move(-EdgeAdjuster.Extension.TRAPDOOR.getDistance(false));
        assertEquals(-248.1875, bb.minX());
        assertEquals("-248.1875", field.content);
        assertEquals(-247, bb.maxX());

        minX.move(EdgeAdjuster.Extension.TRAPDOOR.getDistance(false));
        assertEquals("-248.0", field.content);
    }

    @Test
    void playerIsItsHitboxWidth() {
        assertEquals(0.6, EdgeAdjuster.Extension.PLAYER.getDistance(false), 1e-12);
        assertEquals("0.6", EdgeAdjuster.Extension.PLAYER.getSizeText(false));
    }

    @Test
    void invertingUsesTheRestOfAFullBlock() {
        assertEquals("13px", EdgeAdjuster.Extension.TRAPDOOR.getSizeText(true));
        assertEquals(0.8125, EdgeAdjuster.Extension.TRAPDOOR.getDistance(true));
        // The player and full blocks stay the same
        assertEquals("0.6", EdgeAdjuster.Extension.PLAYER.getSizeText(true));
        assertEquals(0.6, EdgeAdjuster.Extension.PLAYER.getDistance(true), 1e-12);
        assertEquals("16px", EdgeAdjuster.Extension.BLOCK.getSizeText(true));
    }

    @Test
    void laddersAreThinnerIn18() {
        String version = Minecraft.version;
        try {
            Minecraft.version = "1.8.9";
            assertEquals(0.125, EdgeAdjuster.Extension.LADDER.getDistance(false));
            assertEquals("2px", EdgeAdjuster.Extension.LADDER.getSizeText(false));
            Minecraft.version = "1.12.2";
            assertEquals(0.1875, EdgeAdjuster.Extension.LADDER.getDistance(false));
        } finally {
            Minecraft.version = version;
        }
    }
}
