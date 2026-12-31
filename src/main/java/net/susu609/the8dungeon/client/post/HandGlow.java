package net.susu609.the8dungeon.client.post;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.light.DynamicLights;
import net.susu609.the8dungeon.client.light.GlowRegistry;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;

/**
 * Remembers where the glowing parts of the
 * items in the first person hands are.
 * The depth buffer is empty when the hands
 * are drawn, so each hand gets its own third
 * of it: main hand, offhand, no light. The
 * hand_ shaders read it back.
 * Render thread only.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class HandGlow {
    private static final int NO_LIGHT = 2;
    /**
     * Main hand and offhand, null = dark.
     */
    private static final Held[] HELD =
            new Held[2];
    private static int hand;
    /**
     * Only between the level and the hands
     * of this frame: a shader mod may draw
     * the hands at another time.
     */
    private static boolean open;

    private HandGlow() {
    }

    static void begin() {
        HELD[0] = null;
        HELD[1] = null;
        hand = NO_LIGHT;
        open = true;
    }

    /**
     * @return true if a hand gives light
     */
    static boolean end() {
        if (!open) return false;
        open = false;
        GL11.glDepthRange(0, 1);
        return HELD[0] != null ||
                HELD[1] != null;
    }

    @SubscribeEvent
    public static void onRenderHand(
            RenderHandEvent event) {
        if (!open) return;
        // The other hand is still waiting to
        // be drawn with its own range.
        if (event.getMultiBufferSource()
                instanceof MultiBufferSource.BufferSource waiting)
            waiting.endBatch();
        hand = DynamicLights.itemLight(
                event.getItemStack()) == 0 ?
                NO_LIGHT : event.getHand() ==
                InteractionHand.MAIN_HAND ?
                0 : 1;
        GL11.glDepthRange(hand / 3.0,
                (hand + 1) / 3.0);
    }

    /**
     * Called just before the item is drawn,
     * when the arm is in its place.
     */
    public static void onRenderItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left, PoseStack arm) {
        if (!open || hand == NO_LIGHT ||
                !context.firstPerson()) return;
        HELD[hand] = new Held(
                GlowRegistry.itemGlow(stack),
                toItem(entity, stack, context,
                        left, arm));
    }

    /**
     * From the screen to the item model, by
     * the same steps as ItemRenderer.
     */
    private static Matrix4f toItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left, PoseStack arm) {
        BakedModel model =
                Minecraft.getInstance()
                        .getItemRenderer()
                        .getModel(stack,
                                entity.level(),
                                entity,
                                entity.getId() +
                                        context.ordinal());
        arm.pushPose();
        ForgeHooksClient.handleCameraTransforms(
                arm, model, context, left);
        arm.translate(-0.5F, -0.5F, -0.5F);
        Matrix4f result = new Matrix4f(
                RenderSystem.getProjectionMatrix())
                .mul(RenderSystem.getModelViewMatrix())
                .mul(arm.last().pose())
                .invert();
        arm.popPose();
        return result;
    }

    static void upload(EffectInstance effect) {
        upload(effect, "Main", HELD[0]);
        upload(effect, "Off", HELD[1]);
    }

    private static void upload(
            EffectInstance effect, String name,
            @Nullable Held held) {
        if (held == null) {
            effect.safeGetUniform(name + "Glow")
                    .set(0F, 0F, 0F, 0F);
            return;
        }
        GlowRegistry.Glow glow = held.glow;
        AABB box = glow.box();
        effect.safeGetUniform(name + "Glow")
                .set((float) glow.color().x,
                        (float) glow.color().y,
                        (float) glow.color().z,
                        glow.strength());
        effect.safeGetUniform(name + "Min")
                .set((float) box.minX,
                        (float) box.minY,
                        (float) box.minZ);
        effect.safeGetUniform(name + "Max")
                .set((float) box.maxX,
                        (float) box.maxY,
                        (float) box.maxZ);
        effect.safeGetUniform(name + "ToItem")
                .set(held.toItem);
    }

    private record Held(GlowRegistry.Glow glow,
                        Matrix4f toItem) {
    }
}
