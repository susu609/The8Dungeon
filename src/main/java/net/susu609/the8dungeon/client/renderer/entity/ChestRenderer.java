package net.susu609.the8dungeon.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.susu609.the8dungeon.client.model.ChestModel;
import net.susu609.the8dungeon.world.level.block.entity.ChestVisual;
import org.jetbrains.annotations.NotNull;

public class ChestRenderer<T extends Entity & ChestVisual>
        extends EntityRenderer<T> {

    private static final ResourceLocation
            TEXTURE =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/entity/chest" +
                            "/normal.png"
            );
    private final ChestModel<T> model;
    public ChestRenderer(
            EntityRendererProvider.Context context) {
        super(context);

        this.shadowRadius = 0F;
        this.model = new ChestModel<>(
                context.bakeLayer(
                        ChestModel.LAYER_LOCATION)
        );
    }

    @Override
    public void render(
            @NotNull T entity,
            float yaw,
            float partialTick,
            PoseStack pose,
            @NotNull MultiBufferSource buffers,
            int light) {

        pose.pushPose();

        pose.mulPose(Axis.YP.rotationDegrees(
                180F - yaw));
        pose.scale(-1F, -1F, 1F);
        pose.translate(0F, -1.501F, 0F);

        model.setupAnim(
                entity,
                0F,
                0F,
                entity.tickCount + partialTick,
                0F,
                0F
        );

        VertexConsumer consumer =
                buffers.getBuffer(
                        model.renderType(
                                getTextureLocation(
                                        entity))
                );

        model.renderToBuffer(
                pose,
                consumer,
                light,
                OverlayTexture.NO_OVERLAY,
                1F, 1F, 1F, 1F
        );

        pose.popPose();

        super.render(entity, yaw, partialTick,
                pose, buffers, light);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(
            @NotNull T entity) {
        return TEXTURE;
    }
}