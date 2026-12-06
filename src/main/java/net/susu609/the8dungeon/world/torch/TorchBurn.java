package net.susu609.the8dungeon.world.torch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.susu609.the8dungeon.init.ModBlocksRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Thời gian cháy và việc đổi khối của đuốc: torch (sáng) -> torch_off (tắt).
 * Đuốc đứng và đuốc tường dùng chung các hàm này.
 */
public final class TorchBurn {

    /** Số tick đuốc cháy trước khi tắt hẳn: 12000 tick = 10 phút. */
    public static final int LIT_TICKS = 12000;
    public static final int WEAK_TICKS = LIT_TICKS / 4;   // 3000 tick = 2,5 phút
    // TODO: đuốc yếu = thời gian cháy còn 25%: WEAK_TICKS = LIT_TICKS / 4 (3000 tick = 2,5 phút).
    // TODO: hàm đặt đuốc với thời gian cháy tuỳ chỉnh cho DungeonBuilder dùng. Lưu ý level.scheduleTick cùng (pos, block) đã có thì lần gọi sau bị BỎ QUA
    //       (cần kiểm chứng trong game), mà mixin onPlace đã lên lịch LIT_TICKS rồi; nên không thể chỉ gọi thêm scheduleTick(3000) sau setBlock.
    private TorchBurn() {}

    /**
     * Đổi khối tại pos sang khối đích, giữ hướng nếu là đuốc tường.
     *
     * @param standingTo khối đích nếu khối hiện tại là đuốc đứng
     * @param wallTo     khối đích nếu khối hiện tại là đuốc tường
     * @param extinguish true thì phát tiếng xì và hạt khói
     */
    public static void convert(ServerLevel level, BlockPos pos, BlockState from,
                               Block standingTo, Block wallTo, boolean extinguish) {
        boolean wall = from.getBlock() instanceof WallTorchBlock;
        BlockState to = (wall ? wallTo : standingTo).defaultBlockState();
        if (wall) {
            to = to.setValue(WallTorchBlock.FACING, from.getValue(WallTorchBlock.FACING));
        }
        level.setBlock(pos, to, Block.UPDATE_ALL);

        if (extinguish) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F);
            level.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                    6, 0.1, 0.1, 0.1, 0.01);
        }
    }

    // --- Item NBT: lets a picked-up torch keep its burn time ---------------------------------
    // The burn timer of a placed torch is the block's scheduled tick, which vanilla already
    // saves with the chunk, so world save/load needs nothing extra. In an item the timer is
    // only a number in NBT: items do not tick, so burning is paused while in an inventory.

    /** NBT key: remaining burn ticks of a lit torch item. Missing = full LIT_TICKS. */
    public static final String TAG_BURN = "susu609_burn_ticks";
    /** NBT key: lit state stored on the item (the item type already implies it). */
    public static final String TAG_LIT = "susu609_lit";

    public static boolean isLit(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH);
    }

    public static boolean isUnlit(BlockState state) {
        return state.is(ModBlocksRegistry.TORCH_OFF.get())
                || state.is(ModBlocksRegistry.WALL_TORCH_OFF.get());
    }

    /**
     * Remaining burn ticks of a lit torch block, read from its scheduled tick.
     * Returns LIT_TICKS if no tick is found (should not happen for a placed lit torch).
     */
    public static int remainingTicks(ServerLevel level, BlockPos pos, Block block) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.getBlockTicks() instanceof LevelChunkTicks<Block> ticks) {
            long now = level.getGameTime();
            return ticks.getAll()
                    .filter(t -> t.pos().equals(pos) && t.type() == block)
                    .mapToInt(t -> (int) Math.max(0, t.triggerTick() - now))
                    .findFirst()
                    .orElse(LIT_TICKS);
        }
        return LIT_TICKS;
    }

    /** Builds the item for a torch block being picked up, with its state in NBT. */
    public static ItemStack toItem(ServerLevel level, BlockPos pos, BlockState state) {
        if (isLit(state)) {
            int left = remainingTicks(level, pos, state.getBlock());
            if (left > 0) {
                ItemStack stack = new ItemStack(Items.TORCH);
                // A full torch stays tag-free so it still stacks with fresh torches.
                if (left < LIT_TICKS) {
                    CompoundTag tag = stack.getOrCreateTag();
                    tag.putBoolean(TAG_LIT, true);
                    tag.putInt(TAG_BURN, left);
                }
                return stack;
            }
        }
        // Unlit, or lit with no time left: an unlit torch never needs a timer,
        // so it stays tag-free and stacks with other unlit torches.
        return new ItemStack(ModItemsRegistry.TORCH_OFF.get());
    }

    /** Burn ticks to schedule when this item is placed; LIT_TICKS if it carries none. */
    public static int burnTicksOf(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_BURN)) {
            return Math.max(1, tag.getInt(TAG_BURN));
        }
        return LIT_TICKS;
    }

    /**
     * Removes the burn timer at pos. Needed after pickup: otherwise the stale tick
     * would block the next schedule at the same (pos, block), since only the first stays.
     */
    public static void clearTimer(ServerLevel level, BlockPos pos) {
        level.getBlockTicks().clearArea(new BoundingBox(pos));
    }
}
