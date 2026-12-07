package net.susu609.the8dungeon.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.world.entity.Entity;
import net.susu609.the8dungeon.client.effect.ClientEffectStacks;
import net.susu609.the8dungeon.client.particle.BurnVisuals;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Burn V3: body flame attached to the entity.
 * Same quads and FIRE_0/FIRE_1 sprites as
 * vanilla renderFlame, drawn right after the
 * entity model (pose is still at the entity),
 * so the flame moves with it. Height comes
 * from {@link BurnVisuals#flameCoverage}.
 * Client render only: no fire ticks, no damage.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class ModEntityRenderDispatcher {
    @Shadow
    public Camera camera;

    @Inject(method = "render",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
                    shift = At.Shift.AFTER))
    private void susu609$burnFlame(
            Entity entity, double x, double y,
            double z, float yRot,
            float partialTick, PoseStack pose,
            MultiBufferSource buffer, int light,
            CallbackInfo ci) {
        // vanilla already draws full fire
        if (entity.displayFireAnimation()
                || entity.isInvisible()) return;
        int stacks = ClientEffectStacks.get(
                entity,
                ModMobEffectsRegistry.BURN.get());
        float cover =
                BurnVisuals.flameCoverage(stacks);
        if (cover <= 0f) return;
        susu609$flame(pose, buffer, entity,
                cover);
    }

    /**
     * Vanilla renderFlame, but with fewer
     * quad layers: cover is the share of the
     * vanilla fire height to fill. Layers are
     * dropped from the top and the rest is
     * stretched slightly to fit, so the flame
     * keeps its shape instead of squashing.
     */
    private void susu609$flame(PoseStack pose,
                               MultiBufferSource buffer,
                               Entity entity,
                               float cover) {
        TextureAtlasSprite s0 =
                ModelBakery.FIRE_0.sprite();
        TextureAtlasSprite s1 =
                ModelBakery.FIRE_1.sprite();
        float f = entity.getBbWidth() * 1.4F;
        float bodyUnits =
                entity.getBbHeight() / f;
        // vanilla: one 1.4-tall quad every
        // 0.45 while bodyUnits > 0
        int vanillaLayers = Math.max(1,
                (int) Math.ceil(bodyUnits / 0.45F));
        float target = cover * (1.4F +
                (vanillaLayers - 1) * 0.45F);
        int layers = Math.max(1, Math.min(
                vanillaLayers, Math.round(
                        (target - 1.4F) / 0.45F)
                        + 1));
        float sy = target / (1.4F +
                (layers - 1) * 0.45F);
        pose.pushPose();
        pose.scale(f, f * sy, f);
        float half = 0.5F;
        float yOff = 0.0F;
        // camera is null before the first
        // world frame (e.g. a menu preview)
        float camYaw = camera == null ? 0F
                : camera.getYRot();
        pose.mulPose(Axis.YP.rotationDegrees(
                -camYaw));
        pose.translate(0.0F, 0.0F,
                -0.3F + (int) bodyUnits * 0.02F);
        float zOff = 0.0F;
        VertexConsumer vc = buffer.getBuffer(
                Sheets.cutoutBlockSheet());
        PoseStack.Pose last = pose.last();
        for (int i = 0; i < layers; i++) {
            TextureAtlasSprite s =
                    i % 2 == 0 ? s0 : s1;
            float u0 = s.getU0();
            float v0 = s.getV0();
            float u1 = s.getU1();
            float v1 = s.getV1();
            if (i / 2 % 2 == 0) {
                float t = u1;
                u1 = u0;
                u0 = t;
            }
            susu609$v(last, vc, half, -yOff,
                    zOff, u1, v1);
            susu609$v(last, vc, -half, -yOff,
                    zOff, u0, v1);
            susu609$v(last, vc, -half,
                    1.4F - yOff, zOff, u0, v0);
            susu609$v(last, vc, half,
                    1.4F - yOff, zOff, u1, v0);
            yOff -= 0.45F;
            half *= 0.9F;
            zOff += 0.03F;
        }
        pose.popPose();
    }

    private static void susu609$v(
            PoseStack.Pose p, VertexConsumer c,
            float x, float y, float z, float u,
            float v) {
        c.vertex(p.pose(), x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(0, 10)
                .uv2(240)
                .normal(p.normal(), 0.0F, 1.0F,
                        0.0F)
                .endVertex();
    }
}
