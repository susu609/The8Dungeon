package net.susu609.the8dungeon.replay;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.screens.ModTitleScreen;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * What the mod does while a recording of
 * Replay Mod is watched. It keeps the
 * screens of this mod
 * closed: a replay repeats the packets that
 * opened them, and Replay Mod only stops
 * vanilla screens.
 * It also puts the replay list and the
 * controls of this mod in place of those of
 * Replay Mod.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class ReplayView {
    static final Logger LOGGER =
            LogUtils.getLogger();

    private static final String REPLAY_MOD_ID =
            "replaymod";
    private static final String MOD_PACKAGE = "net.susu609.the8dungeon.";
    private static final String REPLAY_PACKAGE =
            MOD_PACKAGE + "replay.";
    private static final int HINT_BACKGROUND =
            0x90000000;

    /**
     * The replay whose controls were already
     * replaced.
     */
    private static Object replaced;
    /** The player asked for the controls of
     * Replay Mod, until this replay is
     * closed. */
    private static boolean ownControls;

    private ReplayView() {
    }

    public static boolean isInstalled() {
        return ModList.get().isLoaded(REPLAY_MOD_ID);
    }

    /** The camera of Replay Mod has a negative entity id, a real player never has. */
    public static boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getId() < 0;
    }

    /** LOWEST: runs after InventoryScreenHook has swapped the screen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(ScreenEvent.Opening event) {
        if (isActive() &&
                isBlocked(
                        event.getNewScreen())) {
            ReplayOpenGui.keep(
                    event.getNewScreen());
            event.setCanceled(true);
        }
        else if (isInstalled() &&
                ReplayModBridge.isReplayList(
                        event.getNewScreen()))
            event.setNewScreen(
                    new ReplayListScreen(
                            event.getCurrentScreen()));
    }

    /**
     * The title screen of the mod has its
     * own Replay button, so the icon of
     * Replay Mod is hidden.
     * Replay Mod adds it after the init
     * event, so this runs before drawing.
     */
    @SubscribeEvent
    public static void onDraw(
            ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof ModTitleScreen screen) ||
                !isInstalled()) return;
        for (GuiEventListener widget :
                screen.children())
            ReplayModBridge.hideOwnButton(widget);
    }

    /** The title screen must still open when the replay is closed. */
    private static boolean isBlocked(
            Screen screen) {
        String name =
                screen.getClass().getName();
        return !(screen instanceof TitleScreen)
                &&
                name.startsWith(MOD_PACKAGE) &&
                !name.startsWith(
                        REPLAY_PACKAGE);
    }

    /** Per frame: a paused replay has no
     * client ticks. */
    @SubscribeEvent
    public static void onFrame(
            TickEvent.RenderTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.START ||
                !isInstalled()) return;
        Object session =
                ReplayModBridge.session();
        if (session != null && !isActive())
            return;   // the world is still
        // loading
        if (session != replaced)
            onSessionChanged(session);
        if (session != null)
            ReplayCamera.onFrame(
                    event.renderTickTime);
    }

    private static void onSessionChanged(Object session) {
        replaced = session;
        ownControls = false;
        ReplayPlayerView.hide();
        ReplayOpenGui.clear();
        if (session == null)
            ClientboundReplayGuiPacket.clear();
        if (session != null) openControls();
    }

    private static void openControls() {
        ReplayModBridge.showOwnControls(false);
        ReplayCamera.set(
                ReplayCamera.Mode.BEHIND);
        Minecraft.getInstance().setScreen(
                new ReplayControlScreen());
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getAction() !=
                GLFW.GLFW_PRESS ||
                mc.screen != null ||
                !hasControls()) return;
        if (mc.options.keyChat.matches(
                event.getKey(),
                event.getScanCode()))
            mc.setScreen(new ReplayControlScreen());
        else if (event.getKey() ==
                GLFW.GLFW_KEY_TAB)
            ReplayPlayerView.toggle();
    }

    private static boolean hasControls() {
        return replaced != null &&
                !ownControls && isActive();
    }

    static void useOwnControls() {
        ownControls = true;
        ReplayPlayerView.hide();
        ReplayCamera.set(
                ReplayCamera.Mode.FREE);
        Minecraft.getInstance().setScreen(null);
        ReplayModBridge.showOwnControls(true);
    }

    @SubscribeEvent
    public static void onRenderPlayer(
            RenderPlayerEvent.Pre event) {
        if (isBehindPlayer() &&
                ReplayCamera.isInsidePlayer(
                        event.getEntity()))
            event.setCanceled(true);
    }

    /**
     * The name would hang in the middle of
     * the picture.
     */
    @SubscribeEvent
    public static void onNameTag(
            RenderNameTagEvent event) {
        if (isBehindPlayer() &&
                event.getEntity() ==
                        ReplayModBridge.recordedPlayer())
            event.setResult(Event.Result.DENY);
    }

    /**
     * The camera aims at nothing, yet
     * vanilla draws a crosshair over every
     * mob it points at.
     */
    @SubscribeEvent
    public static void onOverlay(
            RenderGuiOverlayEvent.Pre event) {
        if (isBehindPlayer() &&
                event.getOverlay() ==
                        VanillaGuiOverlay.CROSSHAIR.type())
            event.setCanceled(true);
        // Tab changes the picture instead of
        // listing players, and nothing may
        // lie over the second picture.
        if (hasControls() &&
                (ReplayPlayerView.isShown() ||
                        event.getOverlay() ==
                                VanillaGuiOverlay.PLAYER_LIST.type()))
            event.setCanceled(true);
    }

    /**
     * True while the replay camera goes
     * through this gate; drawing it would
     * fill the picture.
     */
    public static boolean isCameraInGate(
            GateEntity gate) {
        return isBehindPlayer() &&
                ReplayCamera.isInGate(gate);
    }

    private static boolean isBehindPlayer() {
        return replaced != null && isActive() &&
                ReplayCamera.mode() ==
                        ReplayCamera.Mode.BEHIND;
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !hasControls()) return;
        if (ReplayPlayerView.isShown())
            ReplayPlayerView.render(
                    event.getGuiGraphics(), 4,
                    event.getGuiGraphics()
                            .guiHeight() - 20,
                    -1, -1,
                    event.getPartialTick());
        drawHint(event.getGuiGraphics(), mc);
    }

    private static void drawHint(GuiGraphics g,
                                 Minecraft mc) {
        Component hint = Component.translatable(
                "screen.susu609.replay" +
                        ".control.show");
        int y = g.guiHeight() - 17;
        g.fill(4, y,
                4 + mc.font.width(hint) + 8,
                y + 13, HINT_BACKGROUND);
        g.drawString(mc.font, hint, 8, y + 3,
                0xFFFFFFFF);
    }
}
