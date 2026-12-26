package net.susu609.the8dungeon.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.world.torch.TorchBurn;

/**
 * Right-click a torch (lit or unlit) with an empty main hand to take it,
 * without breaking the block. The lit state and remaining burn time go to the item NBT.
 */
@Mod.EventBusSubscriber(modid = "susu609", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TorchPickupHandler {

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        if (!player.getMainHandItem().isEmpty() || player.isSpectator()) return;

        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (!TorchBurn.isLit(state) && !TorchBurn.isUnlit(state)) return;

        // Both sides cancel: the client swings the arm, the server does the work.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        takeTorch(level, pos, state, player);
    }

    /**
     * Moves the torch block into the
     * player's empty main hand.
     */
    private static void takeTorch(
            ServerLevel level, BlockPos pos,
            BlockState state, Player player) {
        ItemStack item = TorchBurn.toItem(level, pos, state);   // read the timer first
        TorchBurn.clearTimer(level, pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.5F, 1.2F);

        player.setItemInHand(InteractionHand.MAIN_HAND, item);
    }

    /**
     * Once a second, split worn torch stacks
     * above their max size (old saves, or
     * stacks taken from a container).
     */
    @SubscribeEvent
    public static void onPlayerTick(
            TickEvent.PlayerTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.END ||
                event.player.level().isClientSide ||
                event.player.tickCount % 20 !=
                        0)
            return;
        TorchBurn.splitOversized(event.player);
    }
}
