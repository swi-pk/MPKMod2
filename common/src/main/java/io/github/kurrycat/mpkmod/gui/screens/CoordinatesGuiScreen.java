package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Minecraft;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.gui.ComponentScreen;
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

public class CoordinatesGuiScreen extends ComponentScreen {
    public static final String COPIED_MESSAGE = "§aCoordinates copied to clipboard.";
    public static final String TOO_LONG_MESSAGE = "§cThe teleport command is over 100 characters, so it can't be sent.";
    // Chat messages longer than this get cut off by the server
    public static final int MAX_CHAT_LENGTH = 100;
    public static final int MAX_ENTRIES = 100;
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("dd. MMM HH:mm", Locale.ENGLISH);

    /** Coordinates copied this session, newest first. */
    public static final List<Entry> entries = new ArrayList<>();

    private CoordsList coordsList;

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

        coordsList = new CoordsList(
                new Vector2D(0, 0.05),
                new Vector2D(4 / 5D, 0.9)
        );
        addChild(coordsList, PERCENT.ALL, Anchor.TOP_CENTER);
        coordsList.topCover.addChild(
                new Button(
                        "x",
                        new Vector2D(5, 1),
                        new Vector2D(11, 11),
                        mouseButton -> close()
                ),
                PERCENT.NONE, Anchor.CENTER_RIGHT
        );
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
        public CoordsList(Vector2D pos, Vector2D size) {
            this.setPos(pos);
            this.setSize(size);
            this.setTitle("Copied Coordinates");
            for (Entry entry : entries)
                items.add(new CoordsListItem(this, entry));
        }

        @Override
        public void render(Vector2D mouse) {
            super.render(mouse);
            components.forEach(c -> c.render(mouse));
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
