package net.susu609.the8dungeon.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.client.post.HandGlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge's hand event comes before the arm is
 * moved to its place.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ModItemInHandRenderer {
    @Inject(method = "renderItem",
            at = @At("HEAD"))
    private void susu609$handGlow(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left, PoseStack poseStack,
            MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        HandGlow.onRenderItem(entity, stack,
                context, left, poseStack);
    }
}
