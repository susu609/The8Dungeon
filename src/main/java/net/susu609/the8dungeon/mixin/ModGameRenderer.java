package net.susu609.the8dungeon.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.susu609.the8dungeon.client.post.VisualEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge has no event between the first person
 * hands and the clearing of their depth.
 */
@Mixin(GameRenderer.class)
public abstract class ModGameRenderer {
    @Inject(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
                    shift = At.Shift.AFTER))
    private void susu609$handGlow(
            PoseStack poseStack, Camera camera,
            float partialTick,
            CallbackInfo ci) {
        VisualEffects.onHandsDrawn();
    }
}
