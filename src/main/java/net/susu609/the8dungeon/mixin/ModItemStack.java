package net.susu609.the8dungeon.mixin;

import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.world.torch.TorchBurn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A worn torch stacks to 1. Every vanilla
 * merge path (inventory add, slot click,
 * shift-click, item entity merge, hopper)
 * reads ItemStack.getMaxStackSize, so one
 * hook covers them all. Unworn torches keep
 * the normal size.
 */
@Mixin(ItemStack.class)
public abstract class ModItemStack {

    @Inject(method = "getMaxStackSize",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$wornTorchMax(
            CallbackInfoReturnable<Integer> cir) {
        if (TorchBurn.isWornTorch(
                (ItemStack) (Object) this))
            cir.setReturnValue(1);
    }
}
