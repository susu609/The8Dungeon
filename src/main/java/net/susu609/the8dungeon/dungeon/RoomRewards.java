package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Room clear reward: one shared reward per
 * NORMAL/ELITE combat room, chosen once when
 * the
 * room goes COMBAT -> CLEARED.
 * <p>
 * Lifecycle (DungeonSavedData): not resolved
 * -> pending (kind, count, luck, seed stored
 * before spawning) -> done. A pending reward
 * whose spawn failed is retried later while a
 * player is in the room; it is never
 * re-selected.
 * <p>
 * Seeds: dungeon seed -> "room_reward" ->
 * (floor, room id) -> one long. Every part
 * forks its own stream from that long
 * (selection, quantity, position, ejection,
 * chest_loot), so other systems and clear
 * order never shift a reward.
 */
public final class RoomRewards {

    /**
     * LCK used when no player qualifies.
     */
    public static final double DEFAULT_LCK = 5;
    public static final int MIN_GOLD = 1;
    public static final int MAX_GOLD = 4;
    // initial tuning values, not final
    static final double SPAWN_HEIGHT = 0.3;
    static final double H_MIN = 0.02;
    static final double H_MAX = 0.06;
    static final double V_SPEED = 0.2;
    static final int PICKUP_DELAY = 10;
    /**
     * Ticks between retries of a pending
     * reward.
     */
    private static final int RETRY_TICKS = 20;
    private RoomRewards() {
    }

    /**
     * Normal combat rooms, ELITE included
     * (a combat room, not an event). START,
     * SHOP, TREASURE, LIBRARY, MYSTERY (event)
     * and BOSS get their own rewards.
     */
    public static boolean eligible(
            DungeonLayout.Role role) {
        return role == DungeonLayout.Role.NORMAL
                || role ==
                DungeonLayout.Role.ELITE;
    }

    /**
     * LCK - 5 clamped to [-5, 15]; NaN or
     * infinite input counts as LCK 5.
     */
    public static float effectiveLuck(
            double lck) {
        if (!Double.isFinite(lck))
            lck = DEFAULT_LCK;
        return ChestRewards.clampLuck(
                (float) (lck - DEFAULT_LCK));
    }

    // ---- eligibility ----------------------

    /**
     * Average LCK of the given values (sorted
     * first, so order never matters); invalid
     * values count as 5, none -> 5.
     */
    public static double averageLck(
            double[] values) {
        if (values.length == 0)
            return DEFAULT_LCK;
        double[] v = values.clone();
        for (int i = 0; i < v.length; i++)
            if (!Double.isFinite(v[i]))
                v[i] = DEFAULT_LCK;
        Arrays.sort(v);
        double sum = 0;
        for (double d : v) sum += d;
        return sum / v.length;
    }

    // ---- luck -----------------------------

    /**
     * Alive, non-spectator players standing in
     * the room when it is cleared.
     */
    static double roomLck(ServerLevel level,
                          AABB box) {
        List<Double> out = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (p.isAlive() &&
                    !p.isSpectator() &&
                    box.contains(p.position()))
                out.add(p.getAttributeValue(
                        ModAttributesRegistry.LCK.get()));
        return averageLck(out.stream()
                .mapToDouble(
                        Double::doubleValue)
                .toArray());
    }

    /**
     * Percent weights in Kind order; they
     * always sum to 100.
     */
    public static double[] weights(float luck) {
        double e = ChestRewards.clampLuck(luck);
        return new double[]{
                45 - e * 0.5,
                25 - e * 0.3,
                15 + e * 0.6,
                5 + e * 0.2,
                10};
    }

    /**
     * roll in [0, 100).
     */
    public static Kind select(double roll,
                              float luck) {
        double[] w = weights(luck);
        double acc = 0;
        for (int i = 0; i < w.length - 1; i++) {
            acc += w[i];
            if (roll < acc)
                return Kind.values()[i];
        }
        return Kind.EMPTY;
    }

    // ---- selection ------------------------

    public static long rewardSeed(
            long dungeonSeed, int floor,
            int roomId) {
        return new WorldRandom(dungeonSeed)
                .fork("room_reward")
                .at(floor, roomId).nextLong();
    }

    static WorldRandom stream(long seed,
                              String name) {
        return new WorldRandom(seed).fork(name);
    }

    /**
     * Pure: same inputs, same reward.
     */
    public static Pending resolve(long seed,
                                  float luck) {
        luck = ChestRewards.clampLuck(luck);
        Kind k =
                select(stream(seed, "selection")
                                .nextDouble() * 100,
                        luck);
        int count = switch (k) {
            case GOLD ->
                    stream(seed, "quantity")
                            .nextRange(MIN_GOLD,
                                    MAX_GOLD);
            case EMPTY -> 0;
            default -> 1;
        };
        return new Pending(k, count, luck,
                seed);
    }

    public static ItemStack stack(Pending p) {
        return switch (p.kind()) {
            case GOLD -> new ItemStack(
                    Items.GOLD_NUGGET,
                    p.count());
            case FOOD ->
                    new ItemStack(Items.BREAD);
            case RECOVERY ->
                    PotionUtils.setPotion(
                            new ItemStack(
                                    Items.POTION),
                            Potions.HEALING);
            default -> ItemStack.EMPTY;
        };
    }

    public static long chestSeed(long seed) {
        return stream(seed, "chest_loot")
                .nextLong();
    }

    /**
     * Existing pending reward, a newly
     * selected one (stored before spawning),
     * or null when the room is already done.
     */
    public static @Nullable Pending pendingOrResolve(
            DungeonSavedData data, int roomId,
            java.util.function.DoubleSupplier lck) {
        if (data.rewardDone(roomId))
            return null;
        Pending p = data.rewardPending(roomId);
        if (p != null) return p;
        p = resolve(rewardSeed(data.seed(),
                        data.floor(),
                        roomId),
                effectiveLuck(
                        lck.getAsDouble()));
        data.setRewardPending(roomId, p);
        return p;
    }

    /**
     * Called by RoomCombat.clear after the
     * room is CLEARED. Never throws: a
     * failure leaves the reward pending.
     */
    public static void onRoomCleared(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room) {
        try {
            if (!eligible(view.layout()
                    .roleOf(room)))
                return;
            AABB box = DungeonBuilder.roomBox(
                    view.origin(), room);
            Pending p = pendingOrResolve(
                    view.data(), room.id(),
                    () -> roomLck(level, box));
            if (p != null) attempt(level, view,
                    room, p);
        } catch (RuntimeException e) {
            Susu609Mod.LOGGER.error(
                    "Room reward failed for " +
                            "room {}",
                    room.id(), e);
        }
    }

    // ---- lifecycle ------------------------

    /**
     * Retry from RoomEntry while a player is
     * in a CLEARED room.
     */
    static void retry(ServerPlayer player,
                      DungeonView view,
                      DungeonLayout.Room room) {
        if (player.tickCount % RETRY_TICKS != 0)
            return;
        Pending p = view.data()
                .rewardPending(room.id());
        if (p == null) return;
        try {
            attempt(player.serverLevel(), view,
                    room, p);
        } catch (RuntimeException e) {
            Susu609Mod.LOGGER.error(
                    "Room reward retry failed" +
                            " for room {}",
                    room.id(), e);
        }
    }

    private static void attempt(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room,
            Pending p) {
        // Spawned entities carry the reward
        // tag. If the chunk was saved with the
        // reward but the saved data still says
        // pending (crash between the two),
        // the retry finds the tag and only
        // marks the room done: no duplicate.
        if (p.kind() != Kind.EMPTY &&
                alreadySpawned(level, view,
                        room,
                        p)) {
            view.data()
                    .completeReward(room.id());
            return;
        }
        if (spawn(level,
                DungeonBuilder.roomCorner(
                        view.origin(), room),
                room.cellsX() * RoomPreset.CELL,
                room.cellsZ() * RoomPreset.CELL,
                DungeonBuilder.doorPoints(
                        view.layout(), room,
                        view.origin()), p)) {
            view.data()
                    .completeReward(room.id());
            // Write the done flag with the
            // chunk that now holds the reward.
            view.data().setDirty();
        }
    }

    /**
     * Entity tag of a spawned reward.
     */
    public static String tagOf(Pending p) {
        return "susu609_room_reward_" +
                Long.toHexString(p.seed());
    }

    static boolean alreadySpawned(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room,
            Pending p) {
        String tag = tagOf(p);
        return !level.getEntities((Entity) null,
                        DungeonBuilder.roomBox(
                                view.origin()
                                , room),
                        e -> e.getTags().contains(tag))
                .isEmpty();
    }

    /**
     * Reward cell of a real dungeon room
     * (corner, size and doors from the
     * layout); null if none is valid.
     */
    public static int @Nullable [] freeCell(
            ServerLevel level,
            DungeonLayout layout,
            BlockPos origin,
            DungeonLayout.Room room) {
        return freeCell(level,
                DungeonBuilder.roomCorner(
                        origin,
                        room),
                room.cellsX() * RoomPreset.CELL,
                room.cellsZ() * RoomPreset.CELL,
                DungeonBuilder.doorPoints(
                        layout,
                        room, origin));
    }

    /**
     * True when the reward is delivered
     * (EMPTY always is). False: no valid
     * position or the entity was refused; the
     * caller keeps it pending.
     */
    public static boolean spawn(
            ServerLevel level, BlockPos corner,
            int sx, int sz, List<int[]> doors,
            Pending p) {
        if (p.kind() == Kind.EMPTY) return true;
        int[] cell = freeCell(level, corner, sx,
                sz, doors);
        if (cell == null) return false;
        Vec3 at = new Vec3(
                corner.getX() + cell[0] + 0.5,
                corner.getY() + 1,
                corner.getZ() + cell[1] + 0.5);
        Entity e = p.kind() == Kind.CHEST
                ? spawnChest(level, at,
                ChestRewards.facingCenter(
                        cell[0], cell[1], sx,
                        sz),
                p)
                : spawnItem(level, at, p);
        if (e == null) return false;
        playReveal(level, e.getX(), at.y,
                e.getZ());
        return true;
    }

    /**
     * Null when the level refused the entity.
     */
    private static @Nullable Entity spawnChest(
            ServerLevel level, Vec3 at,
            float yaw, Pending p) {
        ChestEntity c =
                ChestRewards.spawn(level,
                        at.x, at.y, at.z, yaw,
                        chestSeed(p.seed()),
                        ChestEntity.Variant.BONUS);
        if (c == null || !c.isAddedToWorld())
            return null;
        c.addTag(tagOf(p));
        return c;
    }

    /**
     * Item popping out near the cell center.
     * Null when the level refused the entity.
     */
    private static @Nullable Entity spawnItem(
            ServerLevel level, Vec3 at,
            Pending p) {
        WorldRandom pos =
                stream(p.seed(), "position");
        double x = at.x +
                (pos.nextDouble() - 0.5) * 0.3;
        double z = at.z +
                (pos.nextDouble() - 0.5) * 0.3;
        ItemEntity e = new ItemEntity(level, x,
                at.y + SPAWN_HEIGHT, z,
                stack(p));
        WorldRandom r =
                stream(p.seed(), "ejection");
        double a = r.nextDouble() * Math.PI * 2;
        double h = H_MIN + r.nextDouble() *
                (H_MAX - H_MIN);
        e.setDeltaMovement(Math.cos(a) * h,
                V_SPEED, Math.sin(a) * h);
        e.setPickUpDelay(PICKUP_DELAY);
        e.addTag(tagOf(p));
        return level.addFreshEntity(e) ? e :
                null;
    }

    private static void playReveal(
            ServerLevel level, double x,
            double y, double z) {
        level.playSound(null, x, y, z,
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.BLOCKS, 1.0F, 1.2F);
        level.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                x, y + 0.5, z, 8, 0.3, 0.2, 0.3,
                0);
    }

    /**
     * Nearest valid floor cell to the room
     * center (ring search, fixed order, so
     * deterministic): sturdy, non-hazardous
     * floor (vanilla WALKABLE), two air
     * blocks, >= 2 blocks from the walls, away
     * from doors (keeps gates and auto-walk
     * paths free), no entity other than items
     * or XP inside (chests, pedestals,
     * players, mobs). Local coordinates.
     */
    public static int @Nullable [] freeCell(
            ServerLevel level, BlockPos corner,
            int sx, int sz, List<int[]> doors) {
        int cx = sx / 2, cz = sz / 2;
        int maxR = Math.max(sx, sz);
        for (int rad = 0; rad < maxR; rad++)
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad;
                     dz++) {
                    if (Math.max(Math.abs(dx),
                            Math.abs(dz)) !=
                            rad)
                        continue;
                    int x = cx + dx, z =
                            cz + dz;
                    if (x < 2 || z < 2 ||
                            x > sx - 3 ||
                            z > sz - 3 ||
                            ChestRewards.nearDoor(
                                    x, z,
                                    doors))
                        continue;
                    if (isFreeWalkableCell(
                            level,
                            corner.offset(x, 1,
                                    z)))
                        return new int[]{x, z};
                }
        return null;
    }

    // ---- spawning -------------------------

    static boolean isFreeWalkableCell(
            ServerLevel level, BlockPos p) {
        BlockPos below = p.below();
        if (!level.getBlockState(below)
                .isFaceSturdy(level, below,
                        Direction.UP))
            return false;
        if (!level.getBlockState(p).isAir() ||
                !level.getBlockState(p.above())
                        .isAir())
            return false;
        // Vanilla mob pathing classification:
        // WALKABLE excludes fire, lava,
        // magma, cactus, berry bush, powder
        // snow, water and their neighbours.
        if (WalkNodeEvaluator
                .getBlockPathTypeStatic(level,
                        p.mutable())
                != BlockPathTypes.WALKABLE)
            return false;
        AABB box =
                new AABB(p, p.offset(1, 2, 1));
        return level.getEntities((Entity) null,
                        box,
                        e -> !(e instanceof ItemEntity)
                                &&
                                !(e instanceof ExperienceOrb))
                .isEmpty();
    }

    public enum Kind {
        GOLD, FOOD, RECOVERY, CHEST, EMPTY
    }

    /**
     * Persisted selection of one room.
     */
    public record Pending(Kind kind, int count,
                          float luck,
                          long seed) {
        static @Nullable Pending load(
                CompoundTag t) {
            try {
                return new Pending(
                        Kind.valueOf(
                                t.getString(
                                        "kind"
                                )),
                        t.getInt("count"),
                        t.getFloat("luck"),
                        t.getLong("seed"));
            } catch (
                    IllegalArgumentException e) {
                return null;
            }
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("kind", kind.name());
            t.putInt("count", count);
            t.putFloat("luck", luck);
            t.putLong("seed", seed);
            return t;
        }
    }
}
