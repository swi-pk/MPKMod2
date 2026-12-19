package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.settings.Settings;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class HistoryTrackerTest {
    @AfterEach
    void reset() {
        Settings.trackOffsetHistory.setValue(false);
        Settings.trackInputHistory.setValue(false);
        HistoryTracker.recordInput("");
        HistoryTracker.OFFSETS.entries.clear();
        HistoryTracker.INPUTS.entries.clear();
    }

    private static LandingBlock landed(double offset) {
        LandingBlock lb = new LandingBlock(BoundingBox3D.ZERO, LandingBlock.LandingMode.HIT);
        lb.totalOffset = offset;
        return lb;
    }

    private static List<String> inputs() {
        List<String> inputs = new ArrayList<>();
        for (HistoryTracker.Entry e : HistoryTracker.INPUTS.entries)
            inputs.add(((HistoryTracker.InputEntry) e).keys + ((HistoryTracker.InputEntry) e).ticks);
        return inputs;
    }

    @Test
    void nothingIsTrackedByDefault() {
        HistoryTracker.recordOffset(landed(0.1));
        HistoryTracker.recordInput("W");
        assertTrue(HistoryTracker.OFFSETS.entries.isEmpty());
        assertTrue(HistoryTracker.INPUTS.entries.isEmpty());
    }

    @Test
    void offsetsAreNewestFirstAndKeepTheirValue() {
        Settings.trackOffsetHistory.setValue(true);
        LandingBlock lb = landed(0.12345678912);
        HistoryTracker.recordOffset(lb);
        lb.totalOffset = -0.5;
        lb.landingMode = LandingBlock.LandingMode.LAND;
        HistoryTracker.recordOffset(lb);

        assertEquals(2, HistoryTracker.OFFSETS.entries.size());
        HistoryTracker.OffsetEntry newest = (HistoryTracker.OffsetEntry) HistoryTracker.OFFSETS.entries.getFirst();
        HistoryTracker.OffsetEntry oldest = (HistoryTracker.OffsetEntry) HistoryTracker.OFFSETS.entries.getLast();
        assertEquals("-0.5", newest.offset);
        assertFalse(newest.landed);
        assertEquals("0.123456789", oldest.offset.replaceFirst("^\\.", "0."));
        assertTrue(oldest.landed);
        assertEquals("Hit", oldest.mode);
    }

    @Test
    void heldKeysCountTicksInOneEntry() {
        Settings.trackInputHistory.setValue(true);
        for (String keys : new String[]{"W", "W", "W", "WJ", "W"}) HistoryTracker.recordInput(keys);
        assertEquals(Arrays.asList("W1", "WJ1", "W3"), inputs());
    }

    @Test
    void turningTrackingOffEndsTheCurrentInput() {
        Settings.trackInputHistory.setValue(true);
        HistoryTracker.recordInput("W");
        Settings.trackInputHistory.setValue(false);
        HistoryTracker.recordInput("W");
        Settings.trackInputHistory.setValue(true);
        HistoryTracker.recordInput("W");
        assertEquals(Arrays.asList("W1", "W1"), inputs());
    }

    @Test
    void heldKeysStartANewEntryAfterClearing() {
        Settings.trackInputHistory.setValue(true);
        HistoryTracker.recordInput("W");
        HistoryTracker.recordInput("W");
        HistoryTracker.INPUTS.clear();
        assertTrue(HistoryTracker.INPUTS.entries.isEmpty());
        HistoryTracker.recordInput("W");
        assertEquals(Arrays.asList("W1"), inputs());
    }

    @Test
    void clearingOffsetsKeepsInputs() {
        Settings.trackOffsetHistory.setValue(true);
        Settings.trackInputHistory.setValue(true);
        HistoryTracker.recordOffset(landed(0.1));
        HistoryTracker.recordInput("W");
        HistoryTracker.OFFSETS.clear();
        HistoryTracker.recordInput("W");
        assertTrue(HistoryTracker.OFFSETS.entries.isEmpty());
        assertEquals(Arrays.asList("W2"), inputs());
    }

    @Test
    void oldEntriesAreDropped() {
        Settings.trackInputHistory.setValue(true);
        for (int i = 0; i < HistoryTracker.MAX_ENTRIES + 10; i++) HistoryTracker.recordInput("" + (char) ('A' + i % 2));
        assertEquals(HistoryTracker.MAX_ENTRIES, HistoryTracker.INPUTS.entries.size());
    }
}
