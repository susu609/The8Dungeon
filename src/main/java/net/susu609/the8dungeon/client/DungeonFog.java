package net.susu609.the8dungeon.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonClientState;
import org.lwjgl.opengl.GL11;

/**
 * Dark fog instead of the blue day sky at
 * the end of a corridor. The dungeon stands
 * in an empty world, so the sky shows
 * wherever a room is not drawn yet.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class DungeonFog {
    private static final float RED = 0.02F;
    private static final float GREEN = 0.02F;
    private static final float BLUE = 0.03F;

    private DungeonFog() {
    }

    @SubscribeEvent
    public static void onComputeFogColor(
            ViewportEvent.ComputeFogColor event) {
        if (!isDark(event.getCamera())) return;
        event.setRed(RED);
        event.setGreen(GREEN);
        event.setBlue(BLUE);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(
            RenderLevelStageEvent event) {
        if (event.getStage() ==
                RenderLevelStageEvent.Stage.AFTER_SKY &&
                isDark(event.getCamera()))
            coverSky();
    }

    /**
     * Sky, sun and stars are drawn over the
     * fog color, nothing else is there yet.
     */
    private static void coverSky() {
        RenderSystem.clearColor(RED, GREEN,
                BLUE, 0F);
        RenderSystem.clear(
                GL11.GL_COLOR_BUFFER_BIT,
                Minecraft.ON_OSX);
    }

    /**
     * Water and lava keep their own fog.
     */
    private static boolean isDark(
            Camera camera) {
        return camera.getFluidInCamera() ==
                FogType.NONE && isInDungeon();
    }

    private static boolean isInDungeon() {
        ClientLevel level =
                Minecraft.getInstance().level;
        return level != null &&
                level.dimension() ==
                        Level.OVERWORLD &&
                DungeonClientState.layout() !=
                        null;
    }
}
