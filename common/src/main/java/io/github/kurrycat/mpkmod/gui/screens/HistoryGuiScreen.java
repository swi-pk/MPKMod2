package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Minecraft;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.gui.ComponentScreen;
import io.github.kurrycat.mpkmod.gui.Theme;
import io.github.kurrycat.mpkmod.gui.components.*;
import io.github.kurrycat.mpkmod.gui.components.Button;
import io.github.kurrycat.mpkmod.gui.interfaces.KeyInputListener;
import io.github.kurrycat.mpkmod.gui.interfaces.MouseInputListener;
import io.github.kurrycat.mpkmod.util.ItrUtil;
import io.github.kurrycat.mpkmod.util.MathUtil;
import io.github.kurrycat.mpkmod.util.Mouse;
import io.github.kurrycat.mpkmod.util.Vector2D;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Window with a tab for everything remembered this session. */
public class HistoryGuiScreen extends ComponentScreen {
    public static final String COPIED_MESSAGE = "§aCoordinates copied to clipboard.";
    public static final String TOO_LONG_MESSAGE = "§cThe teleport command is over 100 characters, so it can't be sent.";
    // Chat messages longer than this get cut off by the server
    public static final int MAX_CHAT_LENGTH = 100;
    public static final int MAX_ENTRIES = 100;
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("dd. MMM HH:mm", Locale.ENGLISH);

    /** Coordinates copied this session, newest first. */
    public static final List<Entry> entries = new ArrayList<>();

    // Kept while the game runs, so the window opens where you left it
    private static Tab tab = Tab.COORDINATES;
    private ScrollableList<?> list;

    /** Copies the player's current position and rotation, and remembers it for the window. */
    public static void copyCurrent() {
        Player.PosAndAngle p = Minecraft.getPosAndAngle();
        if (p == null) return;
        // Yaw in -180..180 like F3, wrapping a float by 360 is exact
        String coords = p.pos.getX() + " " + p.pos.getY() + " " + p.pos.getZ() + " " + MathUtil.wrapDegrees(p.trueYaw) + " " + p.truePitch;
        copy(coords);
        entries.add(0, new Entry(coords));
        if (entries.size() > MAX_ENTRIES) entries.remove(entries.size() - 1);
    }

    public static void copy(String coords) {
        Minecraft.copyToClipboard(coords);
        Minecraft.displayChatMessage(COPIED_MESSAGE);
    }

    /** Types /tp for yourself into chat, unless the command would get cut off. */
    public static void teleport(String coords) {
        String command = "/tp " + Minecraft.getUsername() + " " + coords;
        if (command.length() > MAX_CHAT_LENGTH) Minecraft.displayChatMessage(TOO_LONG_MESSAGE);
        else Minecraft.sendChatMessage(command);
    }

    @Override
    public boolean shouldCreateKeyBind() {
        return true;
    }

    @Override
    public void onGuiInit() {
        super.onGuiInit();

        showTab(tab);
    }

    private void showTab(Tab newTab) {
        tab = newTab;
        if (list != null) removeChild(list);
        HistoryTracker.History history = tab == Tab.OFFSETS ? HistoryTracker.OFFSETS : tab == Tab.INPUTS ? HistoryTracker.INPUTS : null;
        list = history == null ? new CoordsList() : new TrackedList(history);
        list.setPos(new Vector2D(0, 0.05));
        list.setSize(new Vector2D(4 / 5D, 0.9));
        addChild(list, PERCENT.ALL, Anchor.TOP_CENTER);

        list.topCover.setHeight(20, false);
        double x = 5;
        for (Tab t : Tab.values()) {
            double width = FontRenderer.getStringSize(t.title).getX() + 8;
            Button button = new Button(t.title, new Vector2D(x, 0), new Vector2D(width, 13), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT && t != tab) showTab(t);
            });
            if (t == tab) button.normalColor = button.hoverColor = Theme.lightBackground;
            list.topCover.addChild(button, PERCENT.NONE, Anchor.CENTER_LEFT);
            x += width + 3;
        }
        if (history != null)
            list.topCover.addChild(
                    new Button("Clear", new Vector2D(19, 1), new Vector2D(32, 11), mouseButton -> {
                        if (mouseButton != Mouse.Button.LEFT) return;
                        history.clear();
                        showTab(tab);
                    }),
                    PERCENT.NONE, Anchor.CENTER_RIGHT
            );
        list.topCover.addChild(
                new Button(
                        "x",
                        new Vector2D(5, 1),
                        new Vector2D(11, 11),
                        mouseButton -> close()
                ),
                PERCENT.NONE, Anchor.CENTER_RIGHT
        );
    }

    private enum Tab {
        COORDINATES("Copied Coordinates"),
        OFFSETS("Offset History"),
        INPUTS("Input History");

        final String title;

        Tab(String title) {
            this.title = title;
        }
    }

    /** Gray text in the middle of an empty list. */
    private static void drawNotice(ScrollableList<?> list, String... lines) {
        Vector2D center = list.content.getDisplayedPos().add(list.content.getDisplayedSize().div(2));
        for (int i = 0; i < lines.length; i++)
            FontRenderer.drawCenteredString(lines[i], center.add(0, (i - (lines.length - 1) / 2D) * 12).round(), Color.LIGHT_GRAY, false);
    }

    public static class Entry {
        public final String coords;
        public final String time;
        public String name = "";

        public Entry(String coords) {
            this.coords = coords;
            this.time = TIME_FORMAT.format(new Date());
        }
    }

    public static class CoordsList extends ScrollableList<CoordsListItem> {
        public CoordsList() {
            for (Entry entry : entries)
                items.add(new CoordsListItem(this, entry));
        }

        @Override
        public void render(Vector2D mouse) {
            super.render(mouse);
            components.forEach(c -> c.render(mouse));
            if (items.isEmpty()) drawNotice(this, "No coordinates copied yet.");
        }
    }

    /** Offset or input history, or a notice when it isn't tracked. */
    public static class TrackedList extends ScrollableList<TrackedListItem> {
        private final HistoryTracker.History history;
        private int shown = -1;

        public TrackedList(HistoryTracker.History history) {
            this.history = history;
            // Room for the notice when it was tracked earlier this session and turned off since
            if (!history.isTracked() && !history.entries.isEmpty()) bottomCover.setHeight(16, false);
        }

        @Override
        public void render(Vector2D mouse) {
            if (shown != history.getAdded()) {
                shown = history.getAdded();
                items.clear();
                items.addAll(history.entries.stream().map(e -> new TrackedListItem(this, e)).collect(Collectors.toList()));
            }
            super.render(mouse);
            components.forEach(c -> c.render(mouse));

            if (history.isTracked()) {
                if (items.isEmpty()) drawNotice(this, "Nothing tracked yet.");
            } else if (items.isEmpty())
                drawNotice(this, "This isn't being tracked.", "Turn on \"" + history.getSettingName() + "\" in the options.");
            else
                FontRenderer.drawCenteredString("Tracking is turned off in the options.", bottomCover, Color.LIGHT_GRAY, false);
        }
    }

    public static class TrackedListItem extends ScrollableListItem<TrackedListItem> {
        private final HistoryTracker.Entry entry;

        public TrackedListItem(ScrollableList<TrackedListItem> parent, HistoryTracker.Entry entry) {
            super(parent);
            this.entry = entry;
        }

        public int getHeight() {
            return 14;
        }

        public void render(int index, Vector2D pos, Vector2D size, Vector2D mouse) {
            Renderer2D.drawRectWithEdge(pos, size, 1, LandingBlockGuiScreen.lbListColorBg, LandingBlockGuiScreen.lbListColorItemEdge);
            entry.render(pos, size);
            double timeWidth = FontRenderer.getStringSize(entry.time).getX();
            FontRenderer.drawString(entry.time, pos.add(size.getX() - 6 - timeWidth, 3), Color.GRAY, false);
        }
    }

    public static class CoordsListItem extends ScrollableListItem<CoordsListItem> {
        public final Entry entry;
        public InputField nameField, coordsField;
        public Button copyButton, teleportButton, deleteButton;

        public CoordsListItem(ScrollableList<CoordsListItem> parent, Entry entry) {
            super(parent);
            this.entry = entry;

            nameField = new InputField(entry.name, Vector2D.OFFSCREEN, 100)
                    .setName("Name: ")
                    .setOnContentChange(c -> entry.name = c.getContent());
            nameField.maxLength = 24;
            // Read-only so parts of it can be selected and copied with Ctrl+C
            coordsField = new InputField(entry.coords, Vector2D.OFFSCREEN, 100);
            coordsField.readOnly = true;

            copyButton = new Button("Copy", Vector2D.OFFSCREEN, new Vector2D(30, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) copy(entry.coords);
            });
            teleportButton = new Button("Teleport", Vector2D.OFFSCREEN, new Vector2D(46, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) teleport(entry.coords);
            });
            deleteButton = new Button("x", Vector2D.OFFSCREEN, new Vector2D(11, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) {
                    entries.remove(entry);
                    parent.items.remove(this);
                }
            });
            deleteButton.textColor = Color.RED;
            deleteButton.pressedTextColor = Color.RED;
        }

        public int getHeight() {
            return 33;
        }

        public void render(int index, Vector2D pos, Vector2D size, Vector2D mouse) {
            Renderer2D.drawRectWithEdge(pos, size, 1, LandingBlockGuiScreen.lbListColorBg, LandingBlockGuiScreen.lbListColorItemEdge);

            double rowY = 4;
            nameField.setPos(pos.add(6, rowY).round());
            nameField.setWidth(Math.min(160, size.getX() / 2), false);
            nameField.render(mouse);

            deleteButton.setPos(pos.add(size.getX() - 6 - 11, rowY).round());
            deleteButton.render(mouse);
            teleportButton.setPos(pos.add(size.getX() - 6 - 11 - 3 - 46, rowY).round());
            teleportButton.render(mouse);
            copyButton.setPos(pos.add(size.getX() - 6 - 11 - 3 - 46 - 3 - 30, rowY).round());
            copyButton.render(mouse);

            double row2Y = rowY + 14;
            double timeWidth = FontRenderer.getStringSize(entry.time).getX();
            FontRenderer.drawString(entry.time, pos.add(size.getX() - 6 - timeWidth, row2Y + 2).round(), Color.GRAY, false);

            coordsField.setPos(pos.add(6, row2Y).round());
            coordsField.setWidth(size.getX() - 12 - timeWidth - 6, false);
            coordsField.render(mouse);
        }

        public boolean handleMouseInput(Mouse.State state, Vector2D mousePos, Mouse.Button button) {
            return ItrUtil.orMapAll(
                    ItrUtil.getAllOfType(MouseInputListener.class, nameField, coordsField, copyButton, teleportButton, deleteButton),
                    ele -> ele.handleMouseInput(state, mousePos, button)
            );
        }

        public boolean handleKeyInput(int keyCode, int scanCode, int modifiers, boolean isCharTyped) {
            return ItrUtil.orMapAll(
                    ItrUtil.getAllOfType(KeyInputListener.class, nameField, coordsField),
                    ele -> ele.handleKeyInput(keyCode, scanCode, modifiers, isCharTyped)
            );
        }
    }
}
