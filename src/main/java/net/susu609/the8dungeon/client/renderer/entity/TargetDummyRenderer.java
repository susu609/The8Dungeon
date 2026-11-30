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
import net.susu609.the8dungeon.client.renderer.combat.FloatingDamageRenderer;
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

        poseStack.pushPose();

        poseStack.translate(0.0D, 2.4D, 0.0D);
        poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
        poseStack.scale(-0.025F, -0.025F, 0.025F);

        poseStack.popPose();

        renderDamageNumbers(
                entity,
                partialTick,
                poseStack,
                buffer
        );

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
    private void renderDamageNumbers(
            TargetDummyEntity entity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer) {

        ListTag hits = entity.getDamageHistory();

        for (int i = 0; i < hits.size(); i++) {

            CompoundTag hit = hits.getCompound(i);

            float age = entity.level().getGameTime()
                    - hit.getLong("Time")
                    + partialTick;

            FloatingDamageRenderer.render(
                    poseStack,
                    buffer,
                    entityRenderDispatcher,
                    getFont(),
                    hit.getFloat("Damage"),
                    age,
                    TargetDummyEntity.DAMAGE_LIFETIME,
                    entity.getBbHeight() + 0.2F,
                    hit.getInt("Sequence")
            );
        }
    }
    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull TargetDummyEntity entity) {
        return TEXTURE;
    }
}