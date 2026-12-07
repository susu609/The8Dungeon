package net.susu609.the8dungeon.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.susu609.the8dungeon.client.light.DynamicLightRenderer;
import net.susu609.the8dungeon.client.light.DynamicLights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Raises the block-light part of the packed
 * light used by chunk meshing
 * (vanilla renderer) to the entity dynamic
 * light. Never lowers it, so
 * static light is untouched.
 */
@Mixin(LevelRenderer.class)
public abstract class ModLevelRenderer
        implements DynamicLightRenderer {
    @Shadow
    private ViewArea viewArea;

    @Override
    public boolean susu609$sectionsReady() {
        return viewArea != null;
    }

    @Inject(method = "getLightColor" +
            "(Lnet/minecraft/world/level" +
            "/BlockAndTintGetter;" +
            "Lnet/minecraft/world/level/block" +
            "/state/BlockState;" +
            "Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN"),
            cancellable = true)
    private static void susu609$dynamicLight(
            BlockAndTintGetter level,
            BlockState state, BlockPos pos,
            CallbackInfoReturnable<Integer> cir) {
        int packed = cir.getReturnValueI();
        int block = LightTexture.block(packed);
        if (block >= 15) {
            return;
        }
        int dyn = DynamicLights.blockLight(pos);
        if (dyn > block) {
            cir.setReturnValue(
                    LightTexture.pack(dyn,
                            LightTexture.sky(
                                    packed)));
        }
    }
}
