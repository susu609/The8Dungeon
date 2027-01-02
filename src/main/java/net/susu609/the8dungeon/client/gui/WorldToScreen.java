package net.susu609.the8dungeon.client.gui;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Finds the place of a point of the world on
 * the screen, with the camera of the frame
 * that is being drawn (view bobbing
 * included).
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class WorldToScreen {
    private static final float NEAR = 0.1F;
    private static final Matrix4f VIEW =
            new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    /**
     * GUI pixels of one block at distance 1,
     * for a GUI that is 2 pixels high.
     */
    private static float zoom = 1;

    private WorldToScreen() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(
            RenderLevelStageEvent event) {
        if (event.getStage() !=
                RenderLevelStageEvent.Stage.AFTER_LEVEL)
            return;
        zoom = event.getProjectionMatrix()
                .m11();
        VIEW.set(event.getProjectionMatrix())
                .rotate(Axis.XP.rotationDegrees(
                        event.getCamera()
                                .getXRot()))
                .rotate(Axis.YP.rotationDegrees(
                        event.getCamera()
                                .getYRot() +
                                180));
        camera =
                event.getCamera().getPosition();
    }

    /**
     * Null = behind the camera.
     */
    @Nullable
    static Spot find(GuiGraphics graphics,
                     Vec3 point) {
        Vector4f at =
                VIEW.transform(new Vector4f(
                        (float) (point.x -
                                camera.x),
                        (float) (point.y -
                                camera.y),
                        (float) (point.z -
                                camera.z),
                        1));
        if (at.w < NEAR) return null;
        float halfWidth =
                graphics.guiWidth() / 2F;
        float halfHeight =
                graphics.guiHeight() / 2F;
        return new Spot(
                halfWidth * (1 + at.x / at.w),
                halfHeight * (1 - at.y / at.w),
                halfHeight * zoom / at.w);
    }

    /**
     * x, y in GUI pixels; perBlock: GUI pixels
     * that one block covers there.
     */
    public record Spot(float x, float y,
                       float perBlock) {
    }
}
