package net.susu609.the8dungeon.world.torch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.susu609.the8dungeon.init.ModBlocksRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;

import java.util.HashMap;
import java.util.Map;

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

    /**
     * Hits a torch survives as a weapon.
     */
    public static final int MAX_DURABILITY = 8;
    /**
     * NBT key: hits taken so far (0.
     * .MAX_DURABILITY-1). Missing = 0.
     */
    public static final String TAG_WEAR =
            "susu609_wear";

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

    // --- Durability: a torch is a weapon
    // with MAX_DURABILITY hits
    // -----------------------------
    // Vanilla torches have no max damage, so
    // wear lives in our own NBT key.
    // Missing key = unworn: a fresh torch
    // stays tag-free and still stacks.
    // Only unworn torches stack: a worn
    // torch has max stack size 1 (mixin
    // ModItemStack). Hitting with a stack
    // splits one torch off first, so the
    // rest stays unworn.

    /** Builds the item for a torch block being picked up, with its state in NBT. */
    public static ItemStack toItem(ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack stack =
                toItemNoWear(level, pos, state);
        setWear(stack,
                WearData.get(level).take(pos));
        return stack;
    }

    private static ItemStack toItemNoWear(
            ServerLevel level, BlockPos pos,
            BlockState state) {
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

    /**
     * Lit or unlit torch item.
     */
    public static boolean isTorchItem(
            ItemStack stack) {
        return stack.is(Items.TORCH) ||
                stack.is(
                        ModItemsRegistry.TORCH_OFF.get());
    }

    /**
     * Wear clamped to 0..MAX_DURABILITY-1.
     * Torches saved when the max was 32 may
     * carry a larger value: they read as one
     * hit left instead of breaking or showing
     * a negative bar.
     */
    public static int wearOf(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 :
                clampWear(tag.getInt(TAG_WEAR));
    }

    private static int clampWear(int wear) {
        return Math.max(0, Math.min(wear,
                MAX_DURABILITY - 1));
    }

    /**
     * Sets wear; 0 removes the key (and an
     * empty tag) so the torch stacks again.
     */
    public static void setWear(ItemStack stack,
                               int wear) {
        wear = clampWear(wear);
        if (wear > 0) {
            stack.getOrCreateTag()
                    .putInt(TAG_WEAR, wear);
            return;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        tag.remove(TAG_WEAR);
        if (tag.isEmpty()) stack.setTag(null);
    }

    /**
     * One hit of wear. Returns true if a
     * torch broke (one item consumed).
     * Server side only: the stack syncs to
     * the client through the inventory.
     */
    public static boolean wearOnHit(
            Player player) {
        ItemStack held =
                player.getMainHandItem();
        if (held.getCount() <= 1)
            return wearOnHit(held);
        // Split one torch off. Copies keep the
        // burn/lit NBT. Wear the single torch
        // BEFORE giving the rest back, so the
        // rest cannot merge into the hand slot
        // while it is still unworn.
        ItemStack one = held.copyWithCount(1);
        ItemStack rest = held.copyWithCount(
                held.getCount() - 1);
        boolean broke = wearOnHit(one);
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                one.isEmpty() ? ItemStack.EMPTY
                        : one);
        giveOrDrop(player, rest);
        return broke;
    }

    /**
     * Torch with wear > 0: max stack size 1
     * (mixin ModItemStack).
     */
    public static boolean isWornTorch(
            ItemStack stack) {
        return isTorchItem(stack) &&
                wearOf(stack) > 0;
    }

    /**
     * Splits torch stacks that are larger
     * than their max stack size (worn stacks
     * saved before this rule). The slot keeps
     * the max; the extra goes to free slots
     * or is dropped. Nothing is lost or
     * duplicated: each item moves once.
     */
    public static void splitOversized(
            Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0;
             i < inv.getContainerSize();
             i++) {
            ItemStack s = inv.getItem(i);
            if (!isTorchItem(s)) continue;
            int max = s.getMaxStackSize();
            if (s.getCount() <= max) continue;
            ItemStack extra = s.split(
                    s.getCount() - max);
            giveOrDrop(player, extra);
        }
    }

    /**
     * Inventory first; what does not fit
     * drops at the player's feet.
     */
    private static void giveOrDrop(
            Player player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty())
            player.drop(stack, false);
    }

    /**
     * Wear of one torch (stack of 1). Use
     * wearOnHit(Player) for a held stack.
     */
    public static boolean wearOnHit(
            ItemStack stack) {
        int wear = wearOf(stack) + 1;
        if (wear < MAX_DURABILITY) {
            setWear(stack, wear);
            return false;
        }
        setWear(stack, 0);
        stack.shrink(1);
        return true;
    }

    /**
     * Remembers the wear of a torch item
     * just placed at pos (0 clears any stale
     * entry).
     */
    public static void storeWear(
            ServerLevel level, BlockPos pos,
            ItemStack placed) {
        WearData.get(level)
                .put(pos, wearOf(placed));
    }

    /**
     * Wear of placed torches, per level
     * (data/susu609_torch_wear.dat).
     * Torch blocks have no block entity, so
     * this map is the only place to keep it.
     * Only worn torches have an entry;
     * burning out keeps the entry (same pos).
     */
    public static final class WearData
            extends SavedData {
        private static final String NAME =
                "susu609_torch_wear";
        private final Map<Long, Integer> wear =
                new HashMap<>();

        public static WearData get(
                ServerLevel level) {
            return level.getDataStorage()
                    .computeIfAbsent(
                            WearData::load,
                            WearData::new,
                            NAME);
        }

        private static WearData load(
                CompoundTag tag) {
            WearData data = new WearData();
            long[] pos =
                    tag.getLongArray("pos");
            int[] w = tag.getIntArray("wear");
            for (int i = 0; i <
                    Math.min(pos.length,
                            w.length); i++)
                data.wear.put(pos[i], w[i]);
            return data;
        }

        void put(BlockPos pos, int value) {
            Integer old = value > 0 ?
                    wear.put(pos.asLong(),
                            value) :
                    wear.remove(pos.asLong());
            if (old == null && value <= 0)
                return;
            setDirty();
        }

        /**
         * Returns and removes the wear
         * stored at pos (0 if none).
         */
        int take(BlockPos pos) {
            Integer value =
                    wear.remove(pos.asLong());
            if (value == null) return 0;
            setDirty();
            return value;
        }

        @Override
        public CompoundTag save(
                CompoundTag tag) {
            long[] pos = new long[wear.size()];
            int[] w = new int[wear.size()];
            int i = 0;
            for (Map.Entry<Long, Integer> e :
                    wear.entrySet()) {
                pos[i] = e.getKey();
                w[i++] = e.getValue();
            }
            tag.putLongArray("pos", pos);
            tag.putIntArray("wear", w);
            return tag;
        }
    }
}
