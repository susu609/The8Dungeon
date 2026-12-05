package net.susu609.the8dungeon.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dungeon mushrooms: survive any light level
 * (vanilla needs light below 13) and never
 * spread.
 */
@Mixin(MushroomBlock.class)
public abstract class ModMushroomBlock {

    @Inject(method = "canSurvive",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$anyLight(
            BlockState state, LevelReader level,
            BlockPos pos,
            CallbackInfoReturnable<Boolean> cir) {
        if (DungeonPots.isDungeonFloor(
                level.getBlockState(
                        pos.below()),
                pos.below()))
            cir.setReturnValue(true);
    }

    @Inject(method = "randomTick",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$noSpread(
            BlockState state, ServerLevel level,
            BlockPos pos,
            RandomSource random,
            CallbackInfo ci) {
        if (DungeonPots.isDungeonFloor(
                level.getBlockState(
                        pos.below()),
                pos.below())) ci.cancel();
    }
}
