package net.susu609.the8dungeon.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Vanilla villager-shaped model (head
 * follows the look goals) with the
 * wandering trader skin.
 */
public class MerchantRenderer extends
        MobRenderer<MerchantEntity,
                VillagerModel<MerchantEntity>> {
    private static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/entity/wandering_trader.png");

    private static final int SPEECH_WIDTH = 130;
    /** Not pure white: bloom would blur the letters. */
    private static final int SPEECH_TEXT = 0xFFD8D8D8;
    private static final int SPEECH_PLATE = 0xA0000000;
    private static final float SPEECH_SCALE = 0.02F;
    private static final double SPEECH_GAP = 0.4;

    public MerchantRenderer(
            EntityRendererProvider.Context ctx) {
        super(ctx, new VillagerModel<>(
                ctx.bakeLayer(
                        ModelLayers.WANDERING_TRADER)),
                0.5F);
        addLayer(new CrossedArmsItemLayer<>(this,
                ctx.getItemInHandRenderer()));
    }

    @Override
    public void render(@NotNull MerchantEntity e, float yaw, float partialTick, @NotNull PoseStack pose,
                       @NotNull MultiBufferSource buffers, int light) {
        super.render(e, yaw, partialTick, pose, buffers, light);
        e.speech().ifPresent(text -> renderSpeech(e, text, pose, buffers));
    }

    /** Same look as a text display: wrapped lines on one dark plate, turned to the camera. */
    private void renderSpeech(MerchantEntity e, Component text, PoseStack pose, MultiBufferSource buffers) {
        Font font = getFont();
        List<FormattedCharSequence> lines = font.split(text, SPEECH_WIDTH);
        int width = lines.stream().mapToInt(font::width).max().orElse(0);
        int top = -lines.size() * font.lineHeight;
        pose.pushPose();
        pose.translate(0, e.getBbHeight() + SPEECH_GAP, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.scale(-SPEECH_SCALE, -SPEECH_SCALE, SPEECH_SCALE);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer plate = buffers.getBuffer(RenderType.textBackground());
        float left = -width / 2F - 3, right = width / 2F + 3;
        for (float[] corner : new float[][]{{left, top - 3}, {left, 2}, {right, 2}, {right, top - 3}})
            plate.vertex(matrix, corner[0], corner[1], 0).color(SPEECH_PLATE).uv2(LightTexture.FULL_BRIGHT).endVertex();
        for (int i = 0; i < lines.size(); i++)
            font.drawInBatch(lines.get(i), -font.width(lines.get(i)) / 2F, top + i * font.lineHeight, SPEECH_TEXT,
                    false, matrix, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(
            @NotNull MerchantEntity e) {
        return SKIN;
    }
}
