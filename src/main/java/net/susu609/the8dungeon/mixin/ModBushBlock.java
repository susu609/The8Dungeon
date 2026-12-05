package net.susu609.the8dungeon.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Grass and tall grass normally need dirt
 * below; on the dungeon stone floor they
 * would pop off at the first neighbour
 * update (e.g. a pot breaking next to them).
 */
@Mixin(BushBlock.class)
public abstract class ModBushBlock {

    @Inject(method = "mayPlaceOn",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$dungeonFloor(
            BlockState below, BlockGetter level,
            BlockPos belowPos,
            CallbackInfoReturnable<Boolean> cir) {
        if (DungeonPots.isDungeonFloor(below,
                belowPos))
            cir.setReturnValue(true);
    }
}
