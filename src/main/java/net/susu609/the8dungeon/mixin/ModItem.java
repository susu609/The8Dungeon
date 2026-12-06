package net.susu609.the8dungeon.mixin;

import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.world.torch.TorchBurn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shows the torch wear (TorchBurn.TAG_WEAR)
 * as a normal durability bar.
 * Display only: the wear itself is changed
 * on the server (CombatEvent.onDamage).
 * Same formulas as vanilla Item.getBarWidth
 * / getBarColor.
 */
@Mixin(Item.class)
public abstract class ModItem {

    @Inject(method = "isBarVisible",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$torchBarVisible(
            ItemStack stack,
            CallbackInfoReturnable<Boolean> cir) {
        if (TorchBurn.isTorchItem(stack) &&
                TorchBurn.wearOf(stack) > 0)
            cir.setReturnValue(true);
    }

    @Inject(method = "getBarWidth",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$torchBarWidth(
            ItemStack stack,
            CallbackInfoReturnable<Integer> cir) {
        if (!TorchBurn.isTorchItem(stack))
            return;
        float left = TorchBurn.MAX_DURABILITY -
                TorchBurn.wearOf(stack);
        cir.setReturnValue(Math.round(
                13.0F * left /
                        TorchBurn.MAX_DURABILITY));
    }

    @Inject(method = "getBarColor",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$torchBarColor(
            ItemStack stack,
            CallbackInfoReturnable<Integer> cir) {
        if (!TorchBurn.isTorchItem(stack))
            return;
        float left = TorchBurn.MAX_DURABILITY -
                TorchBurn.wearOf(stack);
        float hue = Math.max(0.0F, left /
                TorchBurn.MAX_DURABILITY);
        cir.setReturnValue(
                Mth.hsvToRgb(hue / 3.0F, 1.0F,
                        1.0F));
    }
}
