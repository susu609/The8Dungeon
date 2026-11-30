package net.susu609.the8dungeon.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.susu609.the8dungeon.client.model.TargetDummyModel;
import net.susu609.the8dungeon.world.entity.TargetDummyEntity;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

public class TargetDummyRenderer extends EntityRenderer<TargetDummyEntity> {

    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/stone.png");
    private final TargetDummyModel<TargetDummyEntity> model;

    public TargetDummyRenderer(EntityRendererProvider.Context ctx) {

        super(ctx);

        this.model = new TargetDummyModel<>(ctx.bakeLayer(TargetDummyModel.LAYER_LOCATION));

        this.shadowRadius = 0.4F;
    }

    @Override
    public void render(@NotNull TargetDummyEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {

        // Render model
        poseStack.pushPose();

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));

        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.5F, 0.0F);

        model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTick, 0.0F, 0.0F);

        model.renderToBuffer(poseStack, buffer.getBuffer(model.renderType(TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);

        poseStack.popPose();

        // Render sát thương độc lập với model
        renderDamageNumbers(entity, partialTick, poseStack, buffer);

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderDamageNumbers(TargetDummyEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer) {

        ListTag hits = entity.getDamageHistory();
        Font font = getFont();

        for (int i = 0; i < hits.size(); i++) {

            CompoundTag hit = hits.getCompound(i);

            float age = entity.level().getGameTime() - hit.getLong("Time") + partialTick;

            float progress = Mth.clamp(age / TargetDummyEntity.DAMAGE_LIFETIME, 0.0F, 1.0F);

            if (progress >= 1.0F) continue;

            float damage = hit.getFloat("Damage");

            String text = String.format(Locale.ROOT, "%.1f", damage);

            float rise = progress * 1.4F;

            float sway = Mth.sin(progress * Mth.TWO_PI * 2.0F) * 0.25F;

            int alpha = (int) (255 * (1.0F - Mth.clamp((progress - 0.65F) / 0.35F, 0.0F, 1.0F)));

            if (alpha < 8) continue;

            int color = (alpha << 24) | 0xFF5555;

            poseStack.pushPose();

            poseStack.translate(0.0F, entity.getBbHeight() + 0.2F + rise, 0.0F);

            // Billboard: chữ luôn hướng về camera.
            poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());

            poseStack.translate(sway, 0.0F, 0.0F);

            float scale = 0.035F;
            poseStack.scale(scale, -scale, scale);

            font.drawInBatch(text, -font.width(text) / 2.0F, 0.0F, color, true, poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);

            poseStack.popPose();
        }
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull TargetDummyEntity entity) {
        return TEXTURE;
    }
}