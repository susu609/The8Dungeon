package net.susu609.the8dungeon.client.gui.widget.character;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A detached vanilla player model: safe to display before a world exists.
 */
public final class CharacterPreview {
    /** Isometric view: seen from above, facing the right of the screen. */
    private static final float PITCH = -30;
    private static final float YAW = 180 + 45;
    /** Height of the soles in model space, where Y points down. */
    private static final float GROUND = 1.5f;
    /** How far the shadow falls behind the player, per block of height. */
    private static final float SHADOW_LENGTH = 0.45f;
    private static final float SHADOW_SHADE = 0.12f;
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");
    /** Model height at the middle of the preview: whole body, and head with torso. */
    private static final float FULL_CENTER = 0.5f;
    private static final float CLOSE_CENTER = 0.08f;
    /** Seconds the view takes to move most of the way between the two. */
    private static final double ZOOM_TIME = 0.1;
    /** Lights from the front right, so the face is bright and the shadow falls behind. */
    private static final Vector3f KEY_LIGHT = new Vector3f(0.9f, -0.75f, 0.45f).normalize();
    private static final Vector3f TOP_LIGHT = new Vector3f(-0.2f, -1, 0.2f).normalize();

    private final PlayerModel<LivingEntity> model;
    private final ResourceLocation skin;
    private final long opened = System.nanoTime();
    private long lastFrame = opened;
    /** 0 is head and torso, 1 is the whole body. */
    private float zoomOut;

    public CharacterPreview(Minecraft minecraft) {
        // Use the default skin and matching regular player geometry; no network or level.
        skin = ResourceLocation.fromNamespaceAndPath("minecraft",
                "textures/entity/player/wide/steve.png");
        model = new PlayerModel<>(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        model.young = false;
    }

    public void render(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
        if (w < 32 || h < 32) return;
        boolean inside = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        animate(mouseX - x - w / 2f, inside);
        updateZoom(inside);
        float full = Math.min(52f, Math.min((h - 8) / 2.05f, w / 1.35f));
        float close = Math.min((h - 4) / 1.35f, w / 1.35f);
        float scale = Mth.lerp(zoomOut, close, full);
        g.flush();
        g.enableScissor(x, y, x + w, y + h);
        PoseStack pose = g.pose();
        pose.pushPose();
        try {
            // Model coordinates are in blocks; Y is down in GUI space.
            pose.translate(x + w / 2.0, y + h / 2.0, 150);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(PITCH));
            pose.mulPose(Axis.YP.rotationDegrees(YAW));
            pose.translate(0, -Mth.lerp(zoomOut, CLOSE_CENTER, FULL_CENTER), 0);
            // Close up, only a stray corner of the shadow would show.
            if (zoomOut > 0.05f) renderShadow(g, pose);
            RenderSystem.setShaderLights(KEY_LIGHT, TOP_LIGHT);
            model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(skin)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            g.flush();
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
            g.disableScissor();
        }
    }

    /** Head follows the mouse while it is over the preview; arms sway slightly. */
    private void animate(float mouseOffset, boolean inside) {
        double seconds = (System.nanoTime() - opened) / 1_000_000_000.0;
        float look = Math.max(-12f, Math.min(12f, mouseOffset * 0.08f));
        model.head.yRot = inside ? (float) Math.toRadians(-look) : 0;
        model.head.xRot = 0;
        model.hat.copyFrom(model.head);
        model.rightArm.zRot = (float) (0.035 + Math.sin(seconds * 1.6) * 0.025);
        model.leftArm.zRot = -model.rightArm.zRot;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    /** Close by default; the whole body, with its shadow, while the mouse is over it. */
    private void updateZoom(boolean inside) {
        long now = System.nanoTime();
        double elapsed = (now - lastFrame) / 1_000_000_000.0;
        lastFrame = now;
        float target = inside ? 1 : 0;
        zoomOut = target + (zoomOut - target) * (float) Math.exp(-elapsed / ZOOM_TIME);
    }

    /** The same model flattened onto the ground, in one opaque dark color. */
    private void renderShadow(GuiGraphics g, PoseStack pose) {
        pose.pushPose();
        // Columns: x stays, y becomes the ground plus a shift in z, z stays.
        pose.last().pose().mul(new Matrix4f(
                1, 0, 0, 0,
                0, 0, -SHADOW_LENGTH, 0,
                0, 0, 1, 0,
                0, GROUND, GROUND * SHADOW_LENGTH, 1));
        model.renderToBuffer(pose, g.bufferSource().getBuffer(RenderType.text(WHITE)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                SHADOW_SHADE, SHADOW_SHADE, SHADOW_SHADE, 1);
        pose.popPose();
        g.flush();
    }
}
