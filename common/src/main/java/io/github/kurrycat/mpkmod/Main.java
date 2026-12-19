package io.github.kurrycat.mpkmod;

import io.github.kurrycat.mpkmod.compatibility.API;
import io.github.kurrycat.mpkmod.compatibility.MCClasses.*;
import io.github.kurrycat.mpkmod.discord.DiscordRPC;
import io.github.kurrycat.mpkmod.events.*;
import io.github.kurrycat.mpkmod.events.Event;
import io.github.kurrycat.mpkmod.gui.TickThread;
import io.github.kurrycat.mpkmod.gui.components.Component;
import io.github.kurrycat.mpkmod.gui.components.InputHistory;
import io.github.kurrycat.mpkmod.gui.infovars.InfoString;
import io.github.kurrycat.mpkmod.gui.infovars.InfoTree;
import io.github.kurrycat.mpkmod.gui.screens.HistoryGuiScreen;
import io.github.kurrycat.mpkmod.gui.screens.HistoryTracker;
import io.github.kurrycat.mpkmod.gui.screens.LandingBlockGuiScreen;
import io.github.kurrycat.mpkmod.gui.screens.main_gui.LabelConfiguration;
import io.github.kurrycat.mpkmod.gui.screens.main_gui.MainGuiScreen;
import io.github.kurrycat.mpkmod.gui.screens.options_gui.OptionsGuiScreen;
import io.github.kurrycat.mpkmod.landingblock.LandingBlock;
import io.github.kurrycat.mpkmod.modules.MPKModule;
import io.github.kurrycat.mpkmod.modules.ModuleManager;
import io.github.kurrycat.mpkmod.settings.Settings;
import io.github.kurrycat.mpkmod.ticks.TimingStorage;
import io.github.kurrycat.mpkmod.util.BoundingBox3D;
import io.github.kurrycat.mpkmod.util.ColorUtil;
import io.github.kurrycat.mpkmod.util.ItrUtil;
import io.github.kurrycat.mpkmod.util.MathUtil;
import io.github.kurrycat.mpkmod.util.Mouse;
import io.github.kurrycat.mpkmod.util.Vector2D;
import io.github.kurrycat.mpkmod.util.Vector3D;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Main implements MPKModule {
    public static boolean discordRpcInitialized = false;

    public static List<Vector2D> mouseMovements = new ArrayList<>();
    public static MainGuiScreen mainGUI;
    public static InfoTree infoTree;

    @Override
    public void init() {
        infoTree = InfoString.createInfoTree();
        API.LOGGER.info("{} infoVars registered", infoTree.getSize());

        Settings.moreTimings.onChange(s -> TimingStorage.init());

        mainGUI = new MainGuiScreen();
        API.registerGUIScreen("main_gui", mainGUI);

        API.registerGUIScreen("lb_gui", new LandingBlockGuiScreen());
        API.registerKeyBinding("lb_set",
                () -> {
                    List<BoundingBox3D> boundingBox3DList = new ArrayList<>(WorldInteraction.getLookingAtCollisionBoundingBoxes());
                    // Blocks without collision (vines, cobwebs) use their whole block space
                    Vector3D lookingAt = boundingBox3DList.isEmpty() ? WorldInteraction.getLookingAt() : null;
                    if (lookingAt != null && !"minecraft:air".equals(WorldInteraction.getBlockName(lookingAt)))
                        boundingBox3DList.add(new BoundingBox3D(lookingAt, lookingAt.add(1)));
                    List<LandingBlock> lbs = LandingBlock.asLandingBlocks(boundingBox3DList);
                    lbs.forEach(lb -> {
                        if (LandingBlockGuiScreen.lbs.contains(lb))
                            LandingBlockGuiScreen.lbs.remove(lb);
                        else {
                            lb.calculateWalls();
                            LandingBlockGuiScreen.addWithNewColor(lb);
                        }
                    });
                }
        );

        API.registerGUIScreen("options_gui", new OptionsGuiScreen());

        API.registerKeyBinding("togglesprint", Minecraft::toggleSprint);

        API.registerKeyBinding("copy_coords", HistoryGuiScreen::copyCurrent);
        API.registerGUIScreen("coords_gui", new HistoryGuiScreen());
    }

    @Override
    public void loaded() {
        // Settings are loaded by now, so moreTimings is known
        TimingStorage.init();
        LabelConfiguration.init();
        EventAPI.init();

        API.LOGGER.info(API.DISCORD_RPC_MARKER, "Starting DiscordRPC...");
        try {
            DiscordRPC.init();
            discordRpcInitialized = true;
        } catch (Exception e) {
            API.LOGGER.error(API.DISCORD_RPC_MARKER, "Unexpected exception while initializing DiscordRPC:");
            e.printStackTrace();
            discordRpcInitialized = false;
        }
        TickThread.startThread();

        EventAPI.addListener(
                new EventAPI.EventListener<OnKeyInputEvent>(event -> {
                    if (Keyboard.getPressedButtons().contains(InputConstants.KEY_F3)) {
                        if (event.keyCode == InputConstants.KEY_M) {
                            if (Keyboard.getPressedButtons().contains(InputConstants.KEY_LSHIFT)) {
                                API.LOGGER.info("Closing all mpkmodules...");
                                ModuleManager.closeAllModules();
                            } else {
                                API.LOGGER.info("Reloading mpkmodules...");
                                ModuleManager.reloadAllModules();
                            }
                        } else if (event.keyCode == InputConstants.KEY_C) {
                            if (!Settings.copyPositionShortcutEnabled.getValue()) return;

                            if (Player.getLatest() == null) return;
                            Player p = Player.getLatest();
                            Minecraft.copyToClipboard(
                                    p.pos.getX() + " " +
                                            p.pos.getY() + " " +
                                            p.pos.getZ() + " " +
                                            p.trueYaw + " " +
                                            p.truePitch
                            );
                        }
                    }
                }, Event.EventType.KEY_INPUT));

        EventAPI.addListener(EventAPI.EventListener.onTickEnd(e -> API.tickTime++));
        EventAPI.addListener(EventAPI.EventListener.onTickEnd(e -> {
            TickThread.setTickables(
                    ItrUtil.getAllOfType(TickThread.Tickable.class, mainGUI.movableComponents)
            );
        }));

        EventAPI.addListener(
                new EventAPI.EventListener<OnMouseInputEvent>(e -> {
                    if (e.dx != 0 || e.dy != 0)
                        mouseMovements.add(new Vector2D(e.dx, e.dy));
                    if (e.button == Mouse.Button.RIGHT && e.state == Mouse.State.DOWN)
                        Player.resetCounters();
                }, Event.EventType.MOUSE_INPUT)
        );

        EventAPI.addListener(
                EventAPI.EventListener.onRenderOverlay(
                        e -> {
                            if (!Settings.displayOverlay.getValue()) return;
                            if (Minecraft.isF3Enabled()) return;

                            Profiler.startSection("components");
                            if (mainGUI != null) {
                                mainGUI.setSize(Renderer2D.getScaledSize());
                                for (Component c : mainGUI.movableComponents) {
                                    Profiler.startSection(c.getClass().getSimpleName());
                                    c.render(new Vector2D(-1, -1));
                                    Profiler.endSection();
                                }
                            }
                            Profiler.endSection();
                        }
                )
        );

        EventAPI.addListener(
                new EventAPI.EventListener<OnRenderWorldOverlayEvent>(
                        e -> {
                            if (!Settings.highlightLandingBlocks.getValue()) return;

                            Profiler.startSection("renderLBOverlays");
                            LandingBlockGuiScreen.lbs.forEach(lb -> {
                                        if (lb.enabled || lb.highlight && lb.boundingBox != null)
                                            Renderer3D.drawBox(
                                                    lb.boundingBox.expand(0.005D),
                                                    // More opaque while hovered in the landing block list
                                                    lb.highlight ? ColorUtil.withAlpha(lb.color, 230) : lb.color,
                                                    e.partialTicks
                                            );
                                    }
                            );
                            Profiler.endSection();
                        },
                        Event.EventType.RENDER_WORLD_OVERLAY
                )
        );

        EventAPI.addListener(
                EventAPI.EventListener.onTickEnd(
                        e -> {
                            Profiler.startSection("calculateLBOffsets");
                            LandingBlockGuiScreen.calculateLBOffsets()
                                    .forEach(lb -> {
                                        HistoryTracker.recordOffset(lb);
                                        if (mainGUI == null) return;
                                        mainGUI.postMessage(
                                                "offset",
                                                MathUtil.formatDecimals(lb.totalOffset, 5, false),
                                                lb.totalOffset >= 0,
                                                lb.color
                                        );
                                    });
                            Profiler.endSection();
                            Profiler.startSection("tickInputHistories");
                            String keysPressed = InputHistory.getKeysPressed();
                            if (keysPressed != null) {
                                HistoryTracker.recordInput(keysPressed);
                                for (Component component : mainGUI.movableComponents) {
                                    if (!(component instanceof InputHistory)) continue;
                                    ((InputHistory) component).onTick(keysPressed);
                                    // They all show the same inputs, so more than one would count each tick twice
                                    break;
                                }
                            }
                            Profiler.endSection();
                        }
                )
        );

        /*EventAPI.addListener(
                EventAPI.EventListener.onTickStart(
                        e -> {
                            if (metronome == 0)
                                SoundManager.playButtonSound();

                            if (metronome == 11) {
                                metronome = 0;
                            } else metronome++;
                        }
                )
        );*/
    }

    @Override
    public void unloaded() {
        throw new UnsupportedOperationException();
    }
}
