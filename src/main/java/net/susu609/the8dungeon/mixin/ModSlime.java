package net.susu609.the8dungeon.mixin;

import net.minecraft.world.entity.monster.Slime;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla tiny slimes (size 1) never deal
 * damage. Pot slimes must stay tiny
 * (no splitting) yet hit for 1, so they are
 * allowed to deal damage.
 */
@Mixin(Slime.class)
public abstract class ModSlime {

    @Inject(method = "isDealsDamage",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$potSlimeDealsDamage(
            CallbackInfoReturnable<Boolean> cir) {
        Slime slime = (Slime) (Object) this;
        if (slime.getTags().contains(
                DungeonPots.SLIME_TAG) &&
                slime.isEffectiveAi())
            cir.setReturnValue(true);
    }
}
