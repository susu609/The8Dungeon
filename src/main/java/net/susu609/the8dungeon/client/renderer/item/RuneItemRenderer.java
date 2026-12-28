package net.susu609.the8dungeon.client.renderer.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.widget.GlowInk;
import net.susu609.the8dungeon.rune.Halo;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

import java.util.Locale;

/**
 * Draws a Rune flat, like glowing text on a
 * sign: the
 * halo, the glyph's dark edge, then the
 * glyph, always
 * at full brightness. Used wherever the item
 * shows:
 * inventory, pedestal and shop.
 */
public final class RuneItemRenderer extends
        BlockEntityWithoutLevelRenderer {
    private static final float PIXEL = 1 / 16f;
    private static final int GLYPH = 16;
    /**
     * One pixel wider than the glyph on each
     * side.
     */
    private static final int HALO = 18;
    /**
     * Keeps the glyph in front of the halo
     * without a visible gap.
     */
    private static final float LAYER = 0.002f;

    private static RuneItemRenderer instance;

    private RuneItemRenderer(
            Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(),
                minecraft.getEntityModels());
    }

    /**
     * Created on first use: the game has no
     * dispatcher yet while items register.
     */
    public static RuneItemRenderer get() {
        if (instance == null) instance =
                new RuneItemRenderer(
                        Minecraft.getInstance());
        return instance;
    }

    /**
     * One side; the render types hide it
     * from behind.
     */
    private static void renderFace(
            RuneDefinition rune, Matrix4f pose,
            MultiBufferSource buffers) {
        Halo halo =
                rune == null ? Halo.OFFENSE :
                        rune.effect().halo;
        square(buffers.getBuffer(
                        RenderType.text(
                                haloTexture(halo))),
                pose, 0, 0, 0, HALO, 1);
        if (rune == null) return;
        ResourceLocation glyph =
                glyphTexture(rune.id());
        VertexConsumer edge = buffers.getBuffer(
                RenderType.text(glyph));
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                if (dx != 0 || dy != 0)
                    square(edge, pose, dx, dy,
                            LAYER, GLYPH,
                            GlowInk.EDGE);
        square(buffers.getBuffer(
                        RenderType.textPolygonOffset(
                                glyph)), pose
                , 0, 0,
                LAYER, GLYPH, 1);
    }

    /**
     * A whole texture as a square of size
     * pixels, centered at x, y (in pixels).
     */
    private static void square(
            VertexConsumer buffer,
            Matrix4f pose, int x, int y,
            float z,
            int size, float shade) {
        float left = (x - size / 2f) * PIXEL,
                right = (x + size / 2f) * PIXEL;
        float bottom = (y - size / 2f) * PIXEL,
                top = (y + size / 2f) * PIXEL;
        vertex(buffer, pose, left, bottom, z, 0,
                1, shade);
        vertex(buffer, pose, right, bottom, z,
                1, 1, shade);
        vertex(buffer, pose, right, top, z, 1,
                0, shade);
        vertex(buffer, pose, left, top, z, 0, 0,
                shade);
    }

    private static void vertex(
            VertexConsumer buffer,
            Matrix4f pose, float x, float y,
            float z,
            float u, float v, float shade) {
        buffer.vertex(pose, x, y, z)
                .color(shade, shade, shade, 1)
                .uv(u, v)
                .uv2(LightTexture.FULL_BRIGHT)
                .endVertex();
    }

    private static ResourceLocation haloTexture(
            Halo halo) {
        return ResourceLocation.fromNamespaceAndPath(
                Susu609Mod.MODID,
                "textures/rune/halo/" +
                        halo.name().toLowerCase(
                                Locale.ROOT) +
                        ".png");
    }

    private static ResourceLocation glyphTexture(
            String id) {
        return ResourceLocation.fromNamespaceAndPath(
                Susu609Mod.MODID,
                "textures/item/rune/" + id +
                        "_core.png");
    }

    @Override
    public void renderByItem(
            @NotNull ItemStack stack,
            @NotNull ItemDisplayContext context,
            @NotNull PoseStack pose,
            @NotNull MultiBufferSource buffers,
            int light, int overlay) {
        RuneDefinition rune =
                RuneItem.rune(stack);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        renderFace(rune, pose.last().pose(),
                buffers);
        pose.mulPose(
                Axis.YP.rotationDegrees(180));
        renderFace(rune, pose.last().pose(),
                buffers);
        pose.popPose();
    }
}
