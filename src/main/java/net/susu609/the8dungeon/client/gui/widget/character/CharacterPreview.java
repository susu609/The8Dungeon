package net.susu609.the8dungeon.client.gui.widget.character;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * A detached vanilla player model: safe to display before a world exists.
 */
public final class CharacterPreview {
    private final PlayerModel<LivingEntity> model;
    private final ResourceLocation skin;
    private final long opened = System.nanoTime();

    public CharacterPreview(Minecraft minecraft) {
        // Use the default skin and matching regular player geometry; no network or level.
        skin = ResourceLocation.fromNamespaceAndPath("minecraft",
                "textures/entity/player/wide/steve.png");
        model = new PlayerModel<>(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        model.young = false;
    }

    public void render(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
        if (w < 32 || h < 32) return;
        double seconds = (System.nanoTime() - opened) / 1_000_000_000.0;
        float scale = Math.min(52f, Math.min((h - 8) / 2.05f, w / 1.35f));
        float turn = (float) (Math.sin(seconds * 0.65) * 12);
        float look = Math.max(-12f, Math.min(12f, (mouseX - x - w / 2f) * 0.08f));
        boolean inside = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        model.head.yRot = inside ? (float) Math.toRadians(-look) : 0;
        model.head.xRot = 0;
        model.hat.copyFrom(model.head);
        model.rightArm.zRot = (float) (0.035 + Math.sin(seconds * 1.6) * 0.025);
        model.leftArm.zRot = -model.rightArm.zRot;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        g.flush();
        g.enableScissor(x, y, x + w, y + h);
        PoseStack pose = g.pose();
        pose.pushPose();
        try {
            // Model coordinates are in sixteenths of a block; Y is down in GUI space.
            pose.translate(x + w / 2.0, y + h / 2.0 - scale * 0.5, 150);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.YP.rotationDegrees(180 + turn));
            Lighting.setupForEntityInInventory();
            model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(skin)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            g.flush();
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
            g.disableScissor();
        }
    }
}
