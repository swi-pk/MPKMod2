package io.github.kurrycat.mpkmod.gui.screens;

import io.github.kurrycat.mpkmod.compatibility.MCClasses.FontRenderer;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Player;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.Renderer2D;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.WorldInteraction;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.SoundManager;
import io.github.kurrycat.mpkmod.gui.ComponentScreen;
import io.github.kurrycat.mpkmod.gui.Theme;
import io.github.kurrycat.mpkmod.gui.components.*;
import io.github.kurrycat.mpkmod.gui.components.Button;
import io.github.kurrycat.mpkmod.gui.interfaces.KeyInputListener;
import io.github.kurrycat.mpkmod.gui.interfaces.MouseInputListener;
import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.util.*;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LandingBlockGuiScreen extends ComponentScreen {
    public static List<LandingBlock> lbs = new ArrayList<>();
    public static Color lbListColorItemEdge = new Color(255, 255, 255, 95);
    public static Color lbListColorBg = new Color(31, 31, 31, 150);
    private static final int LB_COLOR_COLUMNS = 10;
    /** Colors to choose from, as shown in the color picker: a bright row and a deeper one, both in rainbow order. */
    public static final Color[] LB_COLORS = {
            new Color(255, 68, 68, 157),
            new Color(255, 150, 50, 157),
            new Color(255, 230, 74, 157),
            LandingBlock.DEFAULT_COLOR,
            new Color(40, 215, 160, 157),
            new Color(74, 230, 255, 157),
            new Color(74, 120, 255, 157),
            new Color(190, 90, 255, 157),
            new Color(255, 110, 200, 157),
            new Color(230, 230, 230, 157),

            new Color(170, 35, 55, 157),
            new Color(160, 95, 45, 157),
            new Color(150, 145, 35, 157),
            new Color(35, 140, 55, 157),
            new Color(0, 140, 125, 157),
            new Color(45, 130, 175, 157),
            new Color(55, 75, 200, 157),
            new Color(120, 55, 190, 157),
            new Color(185, 35, 135, 157),
            new Color(0, 0, 0, 157)
    };

    private LBList lbList;
    private DeletePane deletePane;

    /** Adds a landing block in the next color, see {@link #nextColor()}. */
    public static void addWithNewColor(LandingBlock lb) {
        lb.color = nextColor();
        lbs.add(lb);
    }

    /** The unused color that differs most from the used ones, from the bright row first. In order once all are taken. */
    static Color nextColor() {
        if (lbs.isEmpty()) return LandingBlock.DEFAULT_COLOR;
        for (int row = 0; row < LB_COLORS.length; row += LB_COLOR_COLUMNS) {
            Color best = null;
            double bestDifference = 0;
            for (Color c : Arrays.copyOfRange(LB_COLORS, row, row + LB_COLOR_COLUMNS)) {
                // 0 when it's already used
                double difference = lbs.stream().mapToDouble(lb -> colorDifference(c, lb.color)).min().orElse(0);
                if (difference > bestDifference) {
                    best = c;
                    bestDifference = difference;
                }
            }
            if (best != null) return best;
        }
        return LB_COLORS[lbs.size() % LB_COLORS.length];
    }

    /** How different two colors look ("redmean" formula, RGB weighted like the eye sees it). */
    static double colorDifference(Color a, Color b) {
        double red = (a.getRed() + b.getRed()) / 2D;
        int dr = a.getRed() - b.getRed(), dg = a.getGreen() - b.getGreen(), db = a.getBlue() - b.getBlue();
        return Math.sqrt((2 + red / 256) * dr * dr + 4 * dg * dg + (2 + (255 - red) / 256) * db * db);
    }

    /** Saves this tick's offsets and returns the landing blocks that saved one. */
    public static List<LandingBlock> calculateLBOffsets() {
        List<LandingBlock> saved = new ArrayList<>();
        lbs.forEach(lb -> {
            if (lb.saveOffsetIfInRange() != null)
                saved.add(lb);
        });
        return saved;
    }

    @Override
    public boolean shouldCreateKeyBind() {
        return true;
    }

    @Override
    public void onGuiInit() {
        super.onGuiInit();

        lbList = new LBList(
                new Vector2D(0, 0.05),
                new Vector2D(3 / 5D, 0.9)
        );
        addChild(lbList, PERCENT.ALL, Anchor.TOP_CENTER);
        lbList.topCover.addChild(
                new Button(
                        "Delete All",
                        new Vector2D(20, 1),
                        new Vector2D(50, 11),
                        mouseButton -> this.openPane(deletePane)
                ),
                PERCENT.NONE, Anchor.CENTER_RIGHT
        );
        lbList.topCover.addChild(
                new Button(
                        "x",
                        new Vector2D(5, 1),
                        new Vector2D(11, 11),
                        mouseButton -> close()
                ),
                PERCENT.NONE, Anchor.CENTER_RIGHT
        );

        deletePane = new DeletePane();
        passPositionTo(deletePane, PERCENT.ALL, Anchor.CENTER);
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        for (LBListItem item : lbList.getItems()) {
            item.landingBlock.highlight = false;
            // Size or landing mode may have been edited
            item.landingBlock.calculateWalls();
        }
    }

    public void render(Vector2D mouse, float partialTicks) {
        super.render(mouse, partialTicks);
    }

    public static class LBList extends ScrollableList<LBListItem> {
        private static final double SWATCH = 11;
        // Item whose color picker is open, if any
        private LBListItem colorPickerItem = null;
        // Popup to move the edges of an item, if open
        private EdgeAdjuster adjuster = null;

        public LBList(Vector2D pos, Vector2D size) {
            this.setPos(pos);
            this.setSize(size);
            this.setTitle("Landing Blocks");
            updateList();
            Button addLB = new Button("Add LB", new Vector2D(0, 0), new Vector2D(40, 20), mouseButton -> {
                if (Mouse.Button.LEFT.equals(mouseButton)) {
                    Vector3D lookingAt = WorldInteraction.getLookingAt();
                    if (lookingAt != null) {
                        addWithNewColor(new LandingBlock(new BoundingBox3D(lookingAt, lookingAt.add(1))));
                    } else if (Player.getLatest() != null) {
                        addWithNewColor(new LandingBlock(BoundingBox3D.asBlockPos(Player.getLatest().getPos())));
                    } else {
                        addWithNewColor(new LandingBlock(new BoundingBox3D(new Vector3D(0, 0, 0), new Vector3D(0, 0, 0))));
                    }
                    lbs.get(lbs.size() - 1).calculateWalls();
                    items.add(new LBListItem(this, lbs.get(lbs.size() - 1)));
                }
            });
            bottomCover.setHeight(24, false);
            bottomCover.backgroundColor = null;
            bottomCover.addChild(addLB, PERCENT.NONE, Anchor.CENTER);
        }

        public void updateList() {
            items.clear();
            for (LandingBlock lb : lbs) {
                items.add(new LBListItem(this, lb));
            }
        }

        @Override
        public void render(Vector2D mouse) {
            super.render(mouse);
            for (LBListItem item : getItems())
                item.landingBlock.highlight = false;

            Pair<LBListItem, Vector2D> p = getItemAndRelMousePosUnderMouse(mouse);
            if (p != null)
                p.first.landingBlock.highlight = true;

            components.forEach(c -> c.render(mouse));
            if (colorPickerItem == null && adjuster == null && p != null) p.first.renderWallInfo(mouse);
            renderColorPicker(mouse);
            if (adjuster != null && !items.contains(adjuster.item)) adjuster = null;
            if (adjuster != null) adjuster.render(mouse);
        }

        public void openAdjuster(LBListItem item) {
            adjuster = new EdgeAdjuster(item);
        }

        public void toggleColorPicker(LBListItem item) {
            colorPickerItem = colorPickerItem == item ? null : item;
        }

        /** Rows of colors below the item's color button, drawn over the list. */
        private void renderColorPicker(Vector2D mouse) {
            if (colorPickerItem != null && !items.contains(colorPickerItem)) colorPickerItem = null;
            if (colorPickerItem == null) return;

            Vector2D pickerPos = colorPickerPos(colorPickerItem);
            Renderer2D.drawRectWithEdge(pickerPos, colorPickerSize(), 1, new Color(31, 31, 31), lbListColorItemEdge);
            Color next = nextColor();
            for (int i = 0; i < LB_COLORS.length; i++) {
                Vector2D swatchPos = swatchPos(pickerPos, i);
                boolean selected = LB_COLORS[i].equals(colorPickerItem.landingBlock.color);
                boolean hovered = BoundingBox2D.fromPosSize(swatchPos, new Vector2D(SWATCH, SWATCH)).contains(mouse);
                // Black needs a lighter edge to stand out from the background
                boolean black = (LB_COLORS[i].getRGB() & 0xFFFFFF) == 0;
                Renderer2D.drawRectWithEdge(swatchPos, new Vector2D(SWATCH, SWATCH), 1, LB_COLORS[i],
                        selected || hovered ? Color.WHITE : black ? Theme.lightEdge : LB_COLORS[i]);
                // Marks the color the next landing block gets
                if (LB_COLORS[i].equals(next)) Renderer2D.drawRect(swatchPos.add(4, 4), new Vector2D(3, 3), Color.WHITE);
            }
        }

        private Vector2D colorPickerSize() {
            return new Vector2D(LB_COLOR_COLUMNS * (SWATCH + 1) + 3, LB_COLORS.length / LB_COLOR_COLUMNS * (SWATCH + 1) + 3);
        }

        private Vector2D colorPickerPos(LBListItem item) {
            // Right edge lines up with the color button, opening below it
            Vector2D button = item.colorButton.getDisplayedPos();
            return new Vector2D(button.getX() + SWATCH - colorPickerSize().getX(), button.getY() + SWATCH + 1);
        }

        private static Vector2D swatchPos(Vector2D pickerPos, int i) {
            return pickerPos.add(2 + i % LB_COLOR_COLUMNS * (SWATCH + 1), 2 + i / LB_COLOR_COLUMNS * (SWATCH + 1));
        }

        @Override
        public boolean handleMouseInput(Mouse.State state, Vector2D mousePos, Mouse.Button button) {
            if (colorPickerItem != null && state == Mouse.State.DOWN) {
                LBListItem item = colorPickerItem;
                colorPickerItem = null;
                Vector2D pickerPos = colorPickerPos(item);
                for (int i = 0; i < LB_COLORS.length; i++) {
                    if (BoundingBox2D.fromPosSize(swatchPos(pickerPos, i), new Vector2D(SWATCH, SWATCH)).contains(mousePos)) {
                        item.landingBlock.color = LB_COLORS[i];
                        SoundManager.playButtonSound();
                        return true;
                    }
                }
                // Clicking the picker or its button only closes it, anything else still goes through
                if (BoundingBox2D.fromPosSize(pickerPos, colorPickerSize()).contains(mousePos) || item.colorButton.contains(mousePos))
                    return true;
            }
            if (adjuster != null) {
                if (adjuster.handleMouseInput(state, mousePos, button)) return true;
                if (state == Mouse.State.DOWN) {
                    LBListItem item = adjuster.item;
                    adjuster = null;
                    // Its button only closes it, anything else still goes through
                    if (item.adjustButton.contains(mousePos)) return true;
                }
            }
            return super.handleMouseInput(state, mousePos, button);
        }

        @Override
        public boolean handleMouseScroll(Vector2D mousePos, int delta) {
            colorPickerItem = null;
            adjuster = null;
            return super.handleMouseScroll(mousePos, delta);
        }
    }

    public static class LBListItem extends ScrollableListItem<LBListItem> {
        public CheckButton enabled;
        public LandingBlock landingBlock;

        public InputField minX, minY, minZ, maxX, maxY, maxZ;
        public InputField[] fields;

        public boolean collapsed = true;
        public Button collapseButton;
        public Button deleteButton;
        public Button landingModeButton;
        public Button colorButton;
        public Button adjustButton;
        /** Next to minX, maxX, minZ and maxZ, in the order of {@link LandingBlock.Side}. */
        public WallButton[] wallButtons;
        // What the walls were last calculated for
        private BoundingBox3D wallsBoundingBox = null;
        private LandingBlock.LandingMode wallsMode = null;

        public LBListItem(ScrollableList<LBListItem> parent, LandingBlock landingBlock) {
            super(parent);
            this.landingBlock = landingBlock;
            enabled = new CheckButton(Vector2D.ZERO, checked -> {
                landingBlock.enabled = checked;
            });
            enabled.setChecked(landingBlock.enabled);
            minX = new InputField(String.valueOf(landingBlock.boundingBox.getMin().getX()), Vector2D.OFFSCREEN, 25, true)
                    .setName("minX: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMinX(c.getNumber());
                    });
            minY = new InputField(String.valueOf(landingBlock.boundingBox.getMin().getY()), Vector2D.OFFSCREEN, 25, true)
                    .setName("minY: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMinY(c.getNumber());
                    });
            minZ = new InputField(String.valueOf(landingBlock.boundingBox.getMin().getZ()), Vector2D.OFFSCREEN, 25, true)
                    .setName("minZ: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMinZ(c.getNumber());
                    });
            maxX = new InputField(String.valueOf(landingBlock.boundingBox.getMax().getX()), Vector2D.OFFSCREEN, 25, true)
                    .setName("maxX: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMaxX(c.getNumber());
                    });
            maxY = new InputField(String.valueOf(landingBlock.boundingBox.getMax().getY()), Vector2D.OFFSCREEN, 25, true)
                    .setName("maxY: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMaxY(c.getNumber());
                    });
            maxZ = new InputField(String.valueOf(landingBlock.boundingBox.getMax().getZ()), Vector2D.OFFSCREEN, 25, true)
                    .setName("maxZ: ")
                    .setOnContentChange(c -> {
                        if (c.getNumber() != null) landingBlock.boundingBox.setMaxZ(c.getNumber());
                    });

            fields = new InputField[]{minX, minY, minZ, maxX, maxY, maxZ};

            collapseButton = new Button("v", Vector2D.OFFSCREEN, new Vector2D(11, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) collapsed = !collapsed;
            });
            deleteButton = new Button("x", Vector2D.OFFSCREEN, new Vector2D(11, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) {
                    LandingBlockGuiScreen.lbs.remove(landingBlock);
                    parent.items.remove(this);
                }
            });
            deleteButton.textColor = Color.RED;
            deleteButton.pressedTextColor = Color.RED;

            colorButton = new Button("", Vector2D.OFFSCREEN, new Vector2D(11, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) ((LBList) parent).toggleColorPicker(this);
            }) {
                @Override
                public void render(Vector2D mouse) {
                    Renderer2D.drawRectWithEdge(getDisplayedPos(), getDisplayedSize(), 1, landingBlock.color,
                            contains(mouse) ? Color.WHITE : Theme.lightEdge);
                }
            };

            adjustButton = new Button("", Vector2D.OFFSCREEN, new Vector2D(11, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) ((LBList) parent).openAdjuster(this);
            }) {
                @Override
                public void render(Vector2D mouse) {
                    super.render(mouse);
                    // A plus and a minus, thinner than the font's plus-minus sign
                    Color color = isPressed() ? pressedTextColor : textColor;
                    Vector2D pos = getDisplayedPos();
                    Renderer2D.drawRect(pos.add(5, 2), new Vector2D(1, 5), color);
                    Renderer2D.drawRect(pos.add(3, 4), new Vector2D(5, 1), color);
                    Renderer2D.drawRect(pos.add(3, 8), new Vector2D(5, 1), color);
                }
            };

            wallButtons = new WallButton[]{
                    new WallButton(landingBlock, LandingBlock.Side.MIN_X, minX),
                    new WallButton(landingBlock, LandingBlock.Side.MAX_X, maxX),
                    new WallButton(landingBlock, LandingBlock.Side.MIN_Z, minZ),
                    new WallButton(landingBlock, LandingBlock.Side.MAX_Z, maxZ)
            };

            landingModeButton = new Button("", Vector2D.OFFSCREEN, Vector2D.ZERO, mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) {
                    landingBlock.landingMode = landingBlock.landingMode.getNext();
                } else if (Mouse.Button.RIGHT.equals(mouseButton)) {
                    switch (landingBlock.landingMode) {
                        case Z_NEO:
                            landingBlock.boundingBox.setMinZ(landingBlock.boundingBox.getMin().getZ() + 0.6D);
                            landingBlock.boundingBox.setMaxZ(landingBlock.boundingBox.getMax().getZ() - 0.6D);
                            break;
                        case ENTER:
                            // Middle of the block space: the hitbox reaches it when its center is inside, like grabbing a ladder
                            BoundingBox3D bb = landingBlock.boundingBox;
                            double x = Math.floor((bb.minX() + bb.maxX()) / 2), z = Math.floor((bb.minZ() + bb.maxZ()) / 2);
                            bb.setMinX(x + 0.3D).setMaxX(x + 0.7D).setMinZ(z + 0.3D).setMaxZ(z + 0.7D);
                            break;
                        case TOUCH:
                            landingBlock.toggleTwoHigh();
                            break;
                    }
                    updateFields();
                }
            });
        }

        public int getHeight() {
            return collapsed ? 21 : 50;
        }

        /** Shows the landing block's current numbers after something other than typing changed them. */
        private void updateFields() {
            BoundingBox3D bb = landingBlock.boundingBox;
            double[] values = {bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ()};
            for (int i = 0; i < fields.length; i++) fields[i].content = String.valueOf(values[i]);
        }

        /** Looks for walls again when the menu was opened or the landing block was changed. */
        private void updateWalls() {
            if (landingBlock.boundingBox.equals(wallsBoundingBox) && landingBlock.landingMode == wallsMode) return;
            wallsBoundingBox = landingBlock.boundingBox.move(0, 0, 0);
            wallsMode = landingBlock.landingMode;
            landingBlock.calculateWalls();
        }

        /** Says what the hovered wall bar means. */
        private void renderWallInfo(Vector2D mouse) {
            if (collapsed) return;
            for (WallButton button : wallButtons) {
                if (!button.enabled || !button.contains(mouse)) continue;
                String info = button.getInfo();
                double width = FontRenderer.getStringSize(info).getX() + 5;
                // Extends to the left, so it doesn't cover the other buttons
                Vector2D pos = button.getDisplayedPos().add(button.getDisplayedSize().getX() - width, 13);
                Renderer2D.drawRectWithEdge(pos, new Vector2D(width, 13), 1, new Color(31, 31, 31), lbListColorItemEdge);
                FontRenderer.drawString(info, pos.add(3, 3), Color.WHITE, false);
            }
        }

        public void render(int index, Vector2D pos, Vector2D size, Vector2D mouse) {
            Renderer2D.drawRectWithEdge(pos, size, 1, lbListColorBg, lbListColorItemEdge);
            updateWalls();

            if (collapsed)
                FontRenderer.drawString(
                        landingBlock.boundingBox.getMin() + " - " + landingBlock.boundingBox.getMax(),
                        pos.add(size.div(2))
                                .sub(0, FontRenderer.getStringSize(landingBlock.boundingBox.getMin() + " - " + landingBlock.boundingBox.getMax()).getY() / 2D - 1)
                                .sub(FontRenderer.getStringSize(landingBlock.boundingBox.getMin() + " ").getX(), 0)
                                .sub(FontRenderer.getStringSize("-").getX() / 2D, 0),
                        Color.WHITE,
                        false
                );
            else {
                // Leaves room for the wall bars between the second column and the color button
                double fieldWidth = Math.min(size.getX() / 3, size.getX() * (7 / 8D - 1 / 12D - 2 / 5D) - 13 - 9);
                for (int i = 0; i < fields.length; i++) {
                    fields[i].setPos(pos.add(
                            size.getX() / 12 + size.getX() / 5 * 2 * (((int) (i / 3))),
                            size.getY() / 4 * (1 + (i % 3)) - fields[i].getDisplayedSize().getY() / 2
                    ));
                    fields[i].setWidth(fieldWidth, false);
                    fields[i].render(mouse);
                }
            }
            for (WallButton button : wallButtons) {
                button.enabled = !collapsed && landingBlock.landingMode.usesWalls();
                if (!button.enabled) continue;
                button.setPos(button.field.getDisplayedPos().add(button.field.getDisplayedSize().getX(), button.field.getDisplayedSize().getY() / 2 - 5.5).round());
                button.render(mouse);
            }

            enabled.setPos(pos.add(size.getX() / 16 - enabled.getDisplayedSize().getX(), size.getY() / 2 - 5.5).round());
            enabled.render(mouse);

            adjustButton.enabled = !collapsed;
            adjustButton.setPos(pos.add(size.getX() / 16 - 11, size.getY() / 4 * 3 - 5.5).round());
            if (!collapsed) adjustButton.render(mouse);

            collapseButton.setText(collapsed ? "v" : "^");
            collapseButton.textOffset = collapsed ? Vector2D.ZERO : new Vector2D(0, 3);
            collapseButton.setPos(pos.add(size.getX() - size.getX() / 16, size.getY() / (collapsed ? 2 : 3) - 5.5).round());
            collapseButton.render(mouse);

            deleteButton.setPos(pos.add(size.getX() - size.getX() / 8, size.getY() / (collapsed ? 2 : 3) - 5.5).round());
            deleteButton.render(mouse);

            colorButton.setPos(pos.add(size.getX() - size.getX() / 8 - 13, size.getY() / (collapsed ? 2 : 3) - 5.5).round());
            colorButton.render(mouse);

            String mode = landingBlock.landingMode.toString();
            double collapseWidth = collapseButton.getDisplayedSize().getX();
            double modeWidth = Math.max(size.getX() / 16 + collapseWidth, FontRenderer.getStringSize(mode).getX() + 4);
            // Ends where the collapse button ends, longer names extend to the left
            landingModeButton.setPos(pos.add(size.getX() - size.getX() / 16 + collapseWidth - modeWidth, size.getY() / 3 * 2 - 5.5).round());
            landingModeButton.setSize(new Vector2D(modeWidth, 11));
            landingModeButton.enabled = !collapsed;
            landingModeButton.setText(mode);
            if (!collapsed) landingModeButton.render(mouse);
        }

        public boolean handleMouseInput(Mouse.State state, Vector2D mousePos, Mouse.Button button) {
            // Not lazy, since the other elements have to notice clicks outside of them
            boolean wallClicked = !collapsed && ItrUtil.orMapAll(Arrays.asList(wallButtons), ele -> ele.handleMouseInput(state, mousePos, button));
            return wallClicked | ItrUtil.orMapAll(
                    collapsed ? ItrUtil.getAllOfType(MouseInputListener.class, enabled, collapseButton, deleteButton, colorButton, landingModeButton) :
                            ItrUtil.getAllOfType(MouseInputListener.class, minX, minY, minZ, maxX, maxY, maxZ, enabled, collapseButton, deleteButton, colorButton, landingModeButton, adjustButton),
                    ele -> ele.handleMouseInput(state, mousePos, button)
            );
        }

        public boolean handleKeyInput(int keyCode, int scanCode, int modifiers, boolean isCharTyped) {
            return !collapsed && ItrUtil.orMapAll(
                    ItrUtil.getAllOfType(KeyInputListener.class, minX, minY, minZ, maxX, maxY, maxZ),
                    ele -> ele.handleKeyInput(keyCode, scanCode, modifiers, isCharTyped)
            );
        }
    }

    /** Bar that shows whether there's a wall on one side of a landing block, click to change it. */
    public static class WallButton extends Button {
        private static final Color WALL_COLOR = Color.WHITE, NO_WALL_COLOR = new Color(90, 90, 90);
        // Changed by the player
        private static final Color ADDED_COLOR = new Color(90, 200, 255), IGNORED_COLOR = new Color(35, 85, 115);
        private final LandingBlock landingBlock;
        private final LandingBlock.Side side;
        private final InputField field;

        WallButton(LandingBlock landingBlock, LandingBlock.Side side, InputField field) {
            super("", Vector2D.OFFSCREEN, new Vector2D(7, 11), mouseButton -> {
                if (mouseButton == Mouse.Button.LEFT) landingBlock.toggleWall(side);
            });
            this.landingBlock = landingBlock;
            this.side = side;
            this.field = field;
        }

        String getInfo() {
            if (landingBlock.isWallManual(side)) return landingBlock.hasWall(side) ? "Wall added by you" : "Wall ignored by you";
            return landingBlock.hasWall(side) ? "Wall detected" : "No wall detected";
        }

        @Override
        public void render(Vector2D mouse) {
            // The button is wider than the bar, so it's easier to click
            Vector2D pos = getDisplayedPos().add(2, 0);
            Vector2D size = new Vector2D(2, getDisplayedSize().getY());
            boolean wall = landingBlock.hasWall(side);
            Color color = landingBlock.isWallManual(side) ? (wall ? ADDED_COLOR : IGNORED_COLOR) : (wall ? WALL_COLOR : NO_WALL_COLOR);
            // Bars without a wall light up, the others are bright already
            Renderer2D.drawRect(pos, size, contains(mouse) && !wall ? color.brighter() : color);
        }
    }

    public static class DeletePane extends Pane<LandingBlockGuiScreen> {

        public DeletePane() {
            super(Vector2D.ZERO, new Vector2D(0.4, 0.4));

            addChild(
                    new TextRectangle(
                            new Vector2D(0, 10),
                            new Vector2D(100, 40),
                            "Are you sure you want to",
                            null,
                            Color.WHITE
                    ),
                    PERCENT.NONE, Anchor.TOP_CENTER
            );

            addChild(
                    new TextRectangle(
                            new Vector2D(0, 20),
                            new Vector2D(100, 40),
                            "delete all landing blocks?",
                            null,
                            Color.WHITE
                    ),
                    PERCENT.NONE, Anchor.TOP_CENTER
            );

            addChild(
                    new Button(
                            "Cancel",
                            new Vector2D(20, 10),
                            new Vector2D(60, 17),
                            mouseButton -> this.close()
                    ),
                    PERCENT.NONE, Anchor.BOTTOM_LEFT
            );

            addChild(
                    new Button(
                            "Confirm",
                            new Vector2D(20, 10),
                            new Vector2D(60, 17),
                            mouseButton -> {
                                this.paneHolder.lbList.items.clear();
                                LandingBlockGuiScreen.lbs.clear();
                                this.close();
                            }
                    ),
                    PERCENT.NONE, Anchor.BOTTOM_RIGHT
            );
        }
    }
}
