package net.susu609.the8dungeon.client.post;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.light.GlowRegistry;
import net.susu609.the8dungeon.replay.ReplayView;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Optional pixel light with shadows, bloom
 * and color grading of the world, without a
 * shader mod.
 * Runs after the level and before the hand.
 * Of the hand only an item that gives light
 * glows, the HUD stays untouched.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class VisualEffects {
    /**
     * Own file: the default client config
     * name already belongs to DynamicLights.
     */
    public static final String CONFIG_FILE =
            "susu609-visuals.toml";
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.EnumValue<VisualMode>
            MODE;
    private static final ForgeConfigSpec.DoubleValue
            AUTO_MILLIS;
    private static final ForgeConfigSpec.DoubleValue
            BLOOM;
    private static final ForgeConfigSpec.DoubleValue
            GRADING;
    private static final ForgeConfigSpec.DoubleValue
            PIXEL_LIGHT;
    /**
     * Graphics time of the effects in one of
     * the last frames.
     */
    private static double lastMillis;
    private static final int TICK_MILLIS = 50;
    private static long lastReplayTick;

    static {
        ForgeConfigSpec.Builder b =
                new ForgeConfigSpec.Builder();
        b.push("visualEffects");
        MODE = b.comment(
                        "How much the pixel " +
                                "light, bloom" +
                                " and color " +
                                "grading may " +
                                "do. AUTO " +
                                "finds the " +
                                "best level " +
                                "for this " +
                                "computer")
                .defineEnum("mode",
                        VisualMode.AUTO);
        AUTO_MILLIS = b.comment(
                        "AUTO: how long the " +
                                "graphics " +
                                "card may " +
                                "work on the " +
                                "effects in " +
                                "each frame, " +
                                "in milliseconds.",
                        "60 frames per second" +
                                " leave 16.7 " +
                                "for the " +
                                "whole game")
                .defineInRange("autoMillis",
                        4.0, 0.5, 1000);
        BLOOM = b.comment(
                        "Glow around bright " +
                                "pixels, 0 = " +
                                "none")
                .defineInRange("bloom", 0.8, 0,
                        2);
        GRADING = b.comment(
                        "Strength of the " +
                                "color " +
                                "grading, 0 =" +
                                " vanilla " +
                                "colors")
                .defineInRange("grading", 1.0,
                        0, 1);
        PIXEL_LIGHT = b.comment(
                        "Light and shadows in" +
                                " 1/8 block " +
                                "pixels, 0 = " +
                                "none (the " +
                                "most " +
                                "expensive " +
                                "effect)")
                .defineInRange("pixelLight",
                        1.0, 0, 1);
        b.pop();
        SPEC = b.build();
    }

    private VisualEffects() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(
            RenderLevelStageEvent event) {
        VisualQuality quality = quality();
        if (event.getStage() ==
                RenderLevelStageEvent.Stage.AFTER_SKY)
            showVanillaShadows(
                    quality == null ||
                            !ModEvents.CHAIN.hasPixelLight());
        if (event.getStage() !=
                RenderLevelStageEvent.Stage.AFTER_LEVEL)
            return;
        showVanillaShadows(
                true); // only the world is
        // changed, not mobs drawn in a screen
        if (quality == null) return;
        ModEvents.TIMER.begin();
        ModEvents.CHAIN.render(
                Minecraft.getInstance(), event,
                BLOOM.get().floatValue(),
                GRADING.get().floatValue(),
                PIXEL_LIGHT.get().floatValue(),
                quality);
        ModEvents.TIMER.end();
        readTimer();
        if (ModEvents.CHAIN.hasBloom())
            HandGlow.begin();
    }

    /**
     * The hands are on the screen, the HUD
     * is not.
     */
    public static void onHandsDrawn() {
        if (HandGlow.end())
            ModEvents.CHAIN.renderHands(
                    Minecraft.getInstance()
                            .getMainRenderTarget(),
                    BLOOM.get().floatValue());
    }

    /**
     * Null = draw nothing.
     */
    @Nullable
    private static VisualQuality quality() {
        return MODE.get() == VisualMode.AUTO ?
                ModEvents.AUTO.level() :
                MODE.get().quality;
    }

    private static void readTimer() {
        for (double millis =
             ModEvents.TIMER.poll();
             millis >= 0;
             millis = ModEvents.TIMER.poll()) {
            lastMillis = millis;
            if (MODE.get() != VisualMode.AUTO)
                continue;
            ModEvents.AUTO.add(millis,
                    AUTO_MILLIS.get(),
                    PIXEL_LIGHT.get() == 0 ||
                            ModEvents.SCENE.isLit());
        }
        if (quality() == null) closeAll();
    }

    @SubscribeEvent
    public static void onDebugText(
            CustomizeGuiOverlayEvent.DebugText event) {
        if (!Minecraft.getInstance().options.renderDebug ||
                MODE.get() == VisualMode.OFF)
            return;
        VisualQuality quality = quality();
        event.getLeft().add(quality == null ?
                "[The8Dungeon] Visual " +
                        "effects: AUTO, too " +
                        "slow here"
                : String.format(Locale.ROOT,
                "[The8Dungeon] Visual " +
                        "effects: %s%s, GPU %" +
                        ".1f ms",
                MODE.get() == VisualMode.AUTO ?
                        "AUTO " : "", quality,
                lastMillis));
    }

    /**
     * The round vanilla shadow would lie
     * under the pixel shadow. The player's
     * video setting is not touched.
     */
    private static void showVanillaShadows(
            boolean show) {
        Minecraft.getInstance()
                .getEntityRenderDispatcher()
                .setRenderShadow(show);
    }

    @SubscribeEvent
    public static void onClientTick(
            TickEvent.ClientTickEvent event) {
        if (event.phase ==
                TickEvent.Phase.END &&
                !ReplayView.isActive())
            tick(Minecraft.getInstance());
    }

    /**
     * A paused replay has no client ticks,
     * yet the camera moves and the world
     * changes when jumping. So a replay uses
     * the clock instead.
     */
    @SubscribeEvent
    public static void onFrame(
            TickEvent.RenderTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.START ||
                !ReplayView.isActive()) return;
        long now = Util.getMillis();
        if (now - lastReplayTick < TICK_MILLIS)
            return;
        lastReplayTick = now;
        tick(Minecraft.getInstance());
    }

    private static void tick(Minecraft mc) {
        while (ModEvents.MODE_KEY.consumeClick())
            nextMode(mc);
        VisualQuality quality = quality();
        if (quality != null &&
                PIXEL_LIGHT.get() +
                        BLOOM.get() > 0)
            ModEvents.SCENE.tick(mc, quality);
    }

    private static void nextMode(Minecraft mc) {
        MODE.set(MODE.get().next());
        MODE.save();
        ModEvents.AUTO.restart();
        if (MODE.get() == VisualMode.OFF)
            closeAll();
        if (mc.player != null)
            mc.player.displayClientMessage(
                    MODE.get().message(), true);
    }

    /**
     * Gives the video memory back.
     */
    private static void closeAll() {
        ModEvents.CHAIN.close();
        ModEvents.SCENE.close();
    }

    /**
     * Registration events live on the mod
     * bus. The client objects are here and
     * not in the outer class,
     * because a dedicated server loads the
     * outer class to register SPEC.
     */
    @Mod.EventBusSubscriber(
            modid = Susu609Mod.MODID,
            value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private static final KeyMapping
                MODE_KEY = new KeyMapping(
                "key.susu609.visual_effects",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F9,
                "key.categories.susu609");
        private static final PixelLightScene
                SCENE = new PixelLightScene();
        private static final AutoQuality AUTO =
                new AutoQuality();
        private static final GpuTimer TIMER =
                new GpuTimer();
        private static final PostEffectChain
                CHAIN =
                new PostEffectChain(SCENE,
                        AUTO::restart);

        private ModEvents() {
        }

        @SubscribeEvent
        public static void onRegisterKeys(
                RegisterKeyMappingsEvent event) {
            event.register(MODE_KEY);
        }

        @SubscribeEvent
        public static void onRegisterReloadListeners(
                RegisterClientReloadListenersEvent event) {
            // F3+T: drop the compiled
            // shaders, the next frame builds
            // them again.
            event.registerReloadListener(
                    (ResourceManagerReloadListener) manager -> {
                        GlowRegistry.load(
                                manager);
                        CHAIN.reset();
                    });
        }
    }
}
