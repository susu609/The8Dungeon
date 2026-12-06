package net.susu609.the8dungeon.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.susu609.the8dungeon.world.torch.TorchBurn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Placing a torch item that carries a burn time keeps that time instead of resetting it.
 * Same trick as DungeonBuilder.placeTorch: schedule the tick BEFORE setBlock, so the
 * LIT_TICKS that ModBlockBehaviour.onPlace schedules afterwards is ignored
 * (only the first tick for the same (pos, block) is kept).
 */
@Mixin(BlockItem.class)
public abstract class ModBlockItem {

    @Inject(method = "placeBlock", at = @At("HEAD"))
    private void susu609$keepBurnTime(BlockPlaceContext context, BlockState state,
                                      CallbackInfoReturnable<Boolean> cir) {
        Level level = context.getLevel();
        if (level.isClientSide || !TorchBurn.isLit(state)) return;
        int ticks = TorchBurn.burnTicksOf(context.getItemInHand());
        if (ticks >= TorchBurn.LIT_TICKS) return;   // full torch: mixin onPlace handles it
        level.scheduleTick(context.getClickedPos(), state.getBlock(), ticks);
    }
}
