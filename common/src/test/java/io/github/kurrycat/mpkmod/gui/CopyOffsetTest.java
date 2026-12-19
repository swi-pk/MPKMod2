package io.github.kurrycat.mpkmod.gui;

import io.github.kurrycat.mpkmod.util.BoundingBox2D;
import io.github.kurrycat.mpkmod.util.Vector2D;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class CopyOffsetTest {
    private static final Vector2D SCREEN = new Vector2D(200, 100);

    private static BoundingBox2D box(double x, double y, double w, double h) {
        return BoundingBox2D.fromPosSize(new Vector2D(x, y), new Vector2D(w, h));
    }

    private static void assertOffset(double x, double y, List<BoundingBox2D> originals, BoundingBox2D... all) {
        Vector2D offset = ComponentScreen.findCopyOffset(originals, Arrays.asList(all), SCREEN);
        assertEquals(x, offset.getX(), 1e-9);
        assertEquals(y, offset.getY(), 1e-9);
    }

    @Test
    void goesBelowWhenFree() {
        BoundingBox2D label = box(5, 5, 50, 9);
        assertOffset(0, 10, Collections.singletonList(label), label);
    }

    @Test
    void goesAboveAtTheBottomOfTheScreen() {
        BoundingBox2D label = box(5, 90, 50, 9);
        assertOffset(0, -10, Collections.singletonList(label), label);
    }

    @Test
    void goesNextToAListOfLabels() {
        BoundingBox2D label = box(5, 15, 50, 9);
        assertOffset(51, 0, Collections.singletonList(label), box(5, 5, 50, 9), label, box(5, 25, 50, 9));
    }

    @Test
    void severalLabelsKeepTheirLayout() {
        BoundingBox2D first = box(5, 5, 50, 9), second = box(20, 15, 50, 9);
        assertOffset(0, 20, Arrays.asList(first, second), first, second);
    }

    @Test
    void staysOnScreenWithoutAFreeSpot() {
        BoundingBox2D full = box(0, 0, 200, 100);
        assertOffset(0, 0, Collections.singletonList(full), full);
        BoundingBox2D label = box(5, 5, 50, 9);
        assertOffset(5, 5, Collections.singletonList(label), label, full);
    }
}
