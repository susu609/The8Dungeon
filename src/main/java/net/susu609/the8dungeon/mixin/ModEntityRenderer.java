package net.susu609.the8dungeon.mixin;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.susu609.the8dungeon.client.light.DynamicLights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Entity models read light through
 * EntityRenderer.getPackedLightCoords,
 * not through LevelRenderer.getLightColor,
 * so ModLevelRenderer lit the
 * floor and walls but not the models. Same
 * rule here: block light =
 * max(vanilla, dynamic), sky light unchanged.
 */
@Mixin(EntityRenderer.class)
public abstract class ModEntityRenderer {
    @Inject(method = "getPackedLightCoords",
            at = @At("RETURN"),
            cancellable = true)
    private void susu609$dynamicLight(
            Entity entity, float partialTick,
            CallbackInfoReturnable<Integer> cir) {
        int packed = cir.getReturnValueI();
        int block = LightTexture.block(packed);
        if (block >= 15) return;
        int dyn = DynamicLights.blockLight(
                BlockPos.containing(
                        entity.getLightProbePosition(
                                partialTick)));
        if (dyn > block)
            cir.setReturnValue(
                    LightTexture.pack(dyn,
                            LightTexture.sky(
                                    packed)));
    }
}
