package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Minecraft;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.gui.Theme;
import io.github.kurrycat.mpkmod.gui.components.Button;
import io.github.kurrycat.mpkmod.gui.components.InputField;
import io.github.kurrycat.mpkmod.util.BoundingBox2D;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.MathUtil;
import io.github.kurrycat.mpkmod.util.Mouse;
import io.github.kurrycat.mpkmod.util.Vector2D;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Popup that moves the X/Z edges of a landing block by how far a chosen block sticks out from a wall. */
public class EdgeAdjuster {
    private static final double BUTTON = 11, PADDING = 4, GAP = 3, LABEL_WIDTH = 42, EDGE_WIDTH = LABEL_WIDTH + 2 * BUTTON + 1;
    private static final double WIDTH = 2 * PADDING + 2 * EDGE_WIDTH + 8;
    private static final double OPTION_WIDTH = 116, ICON_BUTTON = 17;
    private static final int SECOND_COLUMN = Extension.PIXEL.ordinal();
    private static final Color BACKGROUND = new Color(31, 31, 31), SIZE_COLOR = new Color(190, 190, 190), INVERTED_COLOR = new Color(255, 190, 60);

    /** Kept while the game runs, so the next landing block starts with the same one. */
    private static Extension extension = Extension.LADDER;
    /** Use what's left of a full block instead, so 2px becomes 14px. */
    private static boolean inverted = false;

    public final LandingBlockGuiScreen.LBListItem item;
    private final ExtensionButton selector;
    private final Button invertButton;
    private final List<ExtensionButton> options = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private boolean choosing = false;
    // Pressed inside the popup, so the release belongs to it too
    private boolean pressed = false;

    public EdgeAdjuster(LandingBlockGuiScreen.LBListItem item) {
        this.item = item;
        selector = new ExtensionButton(extension, WIDTH - 2 * PADDING, 13, true, mouseButton -> choosing = !choosing);
        for (Extension option : Extension.values()) {
            options.add(new ExtensionButton(option, OPTION_WIDTH, 4, false, mouseButton -> {
                extension = option;
                choosing = false;
            }));
        }
        invertButton = new Button("Invert", Vector2D.OFFSCREEN, new Vector2D(40, BUTTON), mouseButton -> inverted = !inverted);
        invertButton.hoverColor = Theme.lightBackground;

        BoundingBox3D bb = item.landingBlock.boundingBox;
        edges.add(new Edge("minX", item.minX, bb::minX, bb::setMinX));
        edges.add(new Edge("maxX", item.maxX, bb::maxX, bb::setMaxX));
        edges.add(new Edge("minZ", item.minZ, bb::minZ, bb::setMinZ));
        edges.add(new Edge("maxZ", item.maxZ, bb::maxZ, bb::setMaxZ));
    }

    private Vector2D size() {
        double content = choosing ? SECOND_COLUMN * ICON_BUTTON : 2 * BUTTON + 2;
        return new Vector2D(choosing ? 2 * PADDING + 2 * OPTION_WIDTH : WIDTH, 2 * PADDING + ICON_BUTTON + GAP + content);
    }

    /** Below the landing block, or above it when there's no room, so its numbers stay visible. */
    private Vector2D pos() {
        Vector2D itemPos = item.getDisplayedPos();
        double closedHeight = 2 * PADDING + ICON_BUTTON + GAP + 2 * BUTTON + 2;
        double screenHeight = Renderer2D.getScaledSize().getY();
        double y = itemPos.getY() + item.getDisplayedSize().getY();
        if (y + closedHeight > screenHeight) y = itemPos.getY() - closedHeight;
        // The list of blocks is taller and may cover the numbers while choosing
        y = Math.max(0, Math.min(y, screenHeight - size().getY()));
        return new Vector2D(item.adjustButton.getDisplayedPos().getX(), y).round();
    }

    public void render(Vector2D mouse) {
        Vector2D pos = pos();
        Renderer2D.drawRectWithEdge(pos, size(), 1, BACKGROUND, LandingBlockGuiScreen.lbListColorItemEdge);

        Vector2D content = pos.add(PADDING, PADDING);
        selector.extension = extension;
        selector.setPos(content);
        selector.render(mouse);
        FontRenderer.drawString(choosing ? "^" : "v", content.add(selector.getDisplayedSize().getX() - 9, choosing ? 7 : 4), Color.WHITE, false);

        content = content.add(0, ICON_BUTTON + GAP);
        if (choosing) {
            invertButton.textColor = inverted ? INVERTED_COLOR : Theme.defaultText;
            invertButton.normalColor = inverted ? Theme.lightBackground : Theme.hoverBackground;
            invertButton.setPos(pos.add(size().getX() - PADDING - invertButton.getDisplayedSize().getX(), PADDING + 3));
            invertButton.render(mouse);

            for (int i = 0; i < options.size(); i++) {
                ExtensionButton option = options.get(i);
                option.normalColor = option.extension == extension ? Theme.lightBackground : Theme.NONE;
                option.setPos(content.add(i / SECOND_COLUMN * OPTION_WIDTH, i % SECOND_COLUMN * ICON_BUTTON));
                option.render(mouse);
            }
        } else {
            for (int i = 0; i < edges.size(); i++)
                edges.get(i).render(content.add(i % 2 * (EDGE_WIDTH + 8), i / 2 * (BUTTON + 2)), mouse);
        }
    }

    public boolean contains(Vector2D mousePos) {
        return BoundingBox2D.fromPosSize(pos(), size()).contains(mousePos);
    }

    /** Returns whether the input belonged to the popup. */
    public boolean handleMouseInput(Mouse.State state, Vector2D mousePos, Mouse.Button button) {
        if (state == Mouse.State.DOWN) pressed = contains(mousePos);
        if (!pressed) return false;
        if (state == Mouse.State.UP) pressed = false;

        // Read once, since choosing a block changes it
        boolean wasChoosing = choosing;
        selector.handleMouseInput(state, mousePos, button);
        if (wasChoosing) {
            invertButton.handleMouseInput(state, mousePos, button);
            options.forEach(o -> o.handleMouseInput(state, mousePos, button));
        } else edges.forEach(e -> {
            e.minus.handleMouseInput(state, mousePos, button);
            e.plus.handleMouseInput(state, mousePos, button);
        });
        return true;
    }

    /** How far blocks stick out when placed against a wall, in pixels (1/16 of a block). */
    public enum Extension {
        // As wide as a full block along the wall
        LADDER("Ladder", 2, "ladder"),
        TRAPDOOR("Trapdoor", 3, "trapdoor"),
        DOOR("Door", 3, "wooden_door"),
        // Facing the wall
        PISTON_HEAD("Piston head", 4, "piston"),
        STAIRS("Stairs", 8, "oak_stairs"),
        // Running along the wall
        PANE_SIDE("Pane side", 9, "glass_pane"),
        FENCE("Fence", 10, "fence"),
        FENCE_GATE("Fence gate", 10, "fence_gate"),
        // Only connected on two opposite sides
        THIN_COBBLE_WALL("Thin cobble", 11, "cobblestone_wall"),
        COBBLE_WALL("Cobble wall", 12, "cobblestone_wall"),
        // Extended away from the wall, without the head
        PISTON_BASE("Piston base", 12, "piston"),
        ANVIL("Anvil", 14, "anvil"),
        // Everything else, shown in the second column
        PIXEL("Pixel", 1, null),
        COCOA_1("Cocoa tier 1", 5, "dye", 3),
        COCOA_2("Cocoa tier 2", 7, "dye", 3),
        SKULL("Skull", 8, "skull"),
        // Pointing away from the wall
        PANE_END("Pane end", 8, "glass_pane"),
        COCOA_3("Cocoa tier 3", 9, "dye", 3),
        CHEST("Chest", 15, "chest"),
        BLOCK("Block", 16, "stone"),
        PLAYER("Player", 9.6, "skull", 3);

        final String name;
        final String itemID;
        final int metadata;
        private final double pixels;

        Extension(String name, double pixels, String item) {
            this(name, pixels, item, 0);
        }

        Extension(String name, double pixels, String item, int metadata) {
            this.name = name;
            this.pixels = pixels;
            this.itemID = item == null ? null : "minecraft:" + item;
            this.metadata = metadata;
        }

        /** The player isn't a block, and nothing is left of a full block. */
        public boolean canInvert() {
            return this != PLAYER && this != BLOCK;
        }

        public double getPixels(boolean inverted) {
            return inverted && canInvert() ? 16 - getPixels() : getPixels();
        }

        private double getPixels() {
            // Ladders are 3 pixels thick since 1.9
            if (this == LADDER && Minecraft.version != null && !Minecraft.version.startsWith("1.8")) return 3;
            return pixels;
        }

        public String getSizeText(boolean inverted) {
            if (this == PLAYER) return "0.6";
            return MathUtil.formatDecimals(getPixels(inverted), 1, false) + "px";
        }

        public double getDistance(boolean inverted) {
            return getPixels(inverted) / 16D;
        }
    }

    /** Button with the block's icon in front of its name. */
    private static class ExtensionButton extends Button {
        private Extension extension;
        private final double sizeMargin;
        private final boolean tagInverted;

        ExtensionButton(Extension extension, double width, double sizeMargin, boolean tagInverted, ButtonCallback buttonCallback) {
            super("", Vector2D.OFFSCREEN, new Vector2D(width, ICON_BUTTON), buttonCallback);
            this.extension = extension;
            this.sizeMargin = sizeMargin;
            this.tagInverted = tagInverted;
        }

        @Override
        public void render(Vector2D mouse) {
            super.render(mouse);
            Vector2D pos = getDisplayedPos();
            if (extension.itemID != null) Renderer2D.drawItem(extension.itemID, extension.metadata, pos.add(1, 0.5));
            else Renderer2D.drawRect(pos.add(8, 8), new Vector2D(2, 2), Color.WHITE);
            FontRenderer.drawString(extension.name, pos.add(20, 5), isPressed() ? pressedTextColor : textColor, false);
            boolean showInverted = inverted && extension.canInvert();
            String size = (showInverted && tagInverted ? "inv " : "") + extension.getSizeText(inverted);
            FontRenderer.drawString(size, pos.add(getDisplayedSize().getX() - sizeMargin - FontRenderer.getStringSize(size).getX(), 5), showInverted ? INVERTED_COLOR : SIZE_COLOR, false);
        }
    }

    /** One coordinate with its - and + button. */
    static class Edge {
        final Button minus, plus;
        private final String name;
        private final InputField field;
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;

        Edge(String name, InputField field, DoubleSupplier getter, DoubleConsumer setter) {
            this.name = name;
            this.field = field;
            this.getter = getter;
            this.setter = setter;
            minus = stepButton("-", -1);
            plus = stepButton("+", 1);
        }

        private Button stepButton(String text, int direction) {
            Button button = new Button(text, Vector2D.OFFSCREEN, new Vector2D(BUTTON, BUTTON), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) move(direction * extension.getDistance(inverted));
            });
            // The default is as dark as the popup
            button.normalColor = Theme.hoverBackground;
            button.hoverColor = Theme.lightBackground;
            return button;
        }

        void move(double distance) {
            setter.accept(getter.getAsDouble() + distance);
            field.content = String.valueOf(getter.getAsDouble());
        }

        void render(Vector2D pos, Vector2D mouse) {
            FontRenderer.drawString(name, pos.add(1, 2), Color.WHITE, false);
            minus.setPos(pos.add(LABEL_WIDTH, 0));
            plus.setPos(pos.add(LABEL_WIDTH + BUTTON + 1, 0));
            minus.render(mouse);
            plus.render(mouse);
        }
    }
}
