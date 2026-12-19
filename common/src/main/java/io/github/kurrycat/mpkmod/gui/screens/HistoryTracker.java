package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.settings.BooleanSetting;
import io.github.kurrycat.mpkmod.settings.Settings;
import io.github.kurrycat.mpkmod.util.ColorUtil;
import io.github.kurrycat.mpkmod.util.MathUtil;
import io.github.kurrycat.mpkmod.util.Vector2D;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;

/** Remembers offset messages and inputs of this session for the history window, if turned on in the options. */
public class HistoryTracker {
    public static final int MAX_ENTRIES = 1000;
    public static final History OFFSETS = new History(Settings.trackOffsetHistory);
    public static final History INPUTS = new History(Settings.trackInputHistory);
    // Grows while its keys stay pressed
    private static InputEntry currentInput = null;

    public static void recordOffset(LandingBlock lb) {
        if (OFFSETS.isTracked()) OFFSETS.add(new OffsetEntry(lb));
    }

    /** Called every tick with the pressed keys as shown by the InputHistory component. */
    public static void recordInput(String keys) {
        if (!INPUTS.isTracked()) {
            currentInput = null;
            return;
        }
        if (currentInput != null && currentInput.keys.equals(keys)) {
            currentInput.ticks++;
            return;
        }
        currentInput = new InputEntry(keys);
        INPUTS.add(currentInput);
    }

    public static class History {
        /** Newest first. */
        public final Deque<Entry> entries = new ArrayDeque<>();
        private final BooleanSetting setting;
        // Counts added entries, so the window knows when to update
        private int added = 0;

        History(BooleanSetting setting) {
            this.setting = setting;
        }

        public boolean isTracked() {
            return setting.getValue();
        }

        public String getSettingName() {
            return setting.getDisplayName();
        }

        public int getAdded() {
            return added;
        }

        void add(Entry entry) {
            entries.addFirst(entry);
            if (entries.size() > MAX_ENTRIES) entries.removeLast();
            added++;
        }

        public void clear() {
            entries.clear();
            // Keys still held start a new entry
            if (this == INPUTS) currentInput = null;
        }
    }

    public static abstract class Entry {
        private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm:ss");
        public final String time = TIME_FORMAT.format(new Date());

        /** Draws everything but the time. */
        abstract void render(Vector2D pos, Vector2D size);

        static void drawText(String text, double x, Vector2D pos, Color color) {
            FontRenderer.drawString(text, new Vector2D(x, pos.getY() + 3), color, false);
        }
    }

    /** Looks like its message in the MessageQueue, but more precise and with the landing mode. */
    public static class OffsetEntry extends Entry {
        private static final int DECIMALS = 9;
        public final String offset, mode;
        public final boolean landed;
        private final Color color;

        OffsetEntry(LandingBlock lb) {
            this.offset = MathUtil.formatDecimals(lb.totalOffset, DECIMALS, false);
            this.mode = lb.landingMode.toString();
            this.landed = lb.totalOffset >= 0;
            this.color = lb.color;
        }

        @Override
        void render(Vector2D pos, Vector2D size) {
            // Filled on a landing, otherwise a square
            if (landed) Renderer2D.drawRect(pos.add(1, 1), new Vector2D(98, size.getY() - 2), color);
            else Renderer2D.drawRect(pos.add(5, 4), new Vector2D(5, 5), ColorUtil.withAlpha(color, 255));
            drawText(offset, pos.getX() + 15, pos, Color.WHITE);
            drawText(mode, pos.getX() + 108, pos, Color.GRAY);
        }
    }

    public static class InputEntry extends Entry {
        public final String keys;
        public int ticks = 1;

        InputEntry(String keys) {
            this.keys = keys;
        }

        @Override
        void render(Vector2D pos, Vector2D size) {
            if (keys.trim().isEmpty()) drawText("no keys", pos.getX() + 6, pos, Color.GRAY);
            else FontRenderer.drawMonospaceString(keys, pos.add(6, 3), Color.WHITE, false);
            String text = ticks + (ticks == 1 ? " tick" : " ticks");
            drawText(text, pos.getX() + 84, pos, Color.WHITE);
        }
    }
}
