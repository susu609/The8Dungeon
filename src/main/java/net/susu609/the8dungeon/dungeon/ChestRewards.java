package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reward chests: seeds, loot rolls, item
 * ejection, natural placement and the
 * room-clear bonus chest.
 * <p>
 * RNG streams (all forks of the dungeon
 * seed, never the world/level random):
 * <ul>
 * <li>"chest"/"placement"/(cx,cz): natural
 * chest chance + cell</li>
 * <li>"chest"/"bonus"/(floor,room): bonus
 * chance</li>
 * <li>"chest"/source/(floor,room)/(index):
 * loot seed, assigned when the chest is
 * created</li>
 * <li>loot seed forks "rolls", "roll",
 * "durability", "eject": independent
 * sub-streams of one chest</li>
 * </ul>
 * Luck = LCK - 5, clamped to
 * [{@link #MIN_LUCK}, {@link #MAX_LUCK}]
 * (balance: LCK range is 0..100; above +15
 * bread would hit weight 0 and the weapon
 * share would exceed 20%).
 */
public final class ChestRewards {

    public static final ResourceLocation LOOT =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "gameplay/dungeon_chest");
    /**
     * Used when a second weapon is rolled.
     */
    public static final ResourceLocation
            FILLER =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "gameplay/chest/food");

    /**
     * Only one floor exists so far.
     */
    public static final int FLOOR = 1;
    public static final double BASE_LUCK = 5;
    public static final float MIN_LUCK = -5;
    public static final float MAX_LUCK = 15;
    public static final double MIN_DURABILITY =
            0.10;
    public static final double MAX_DURABILITY =
            0.25;
    public static final int MAX_WEAPONS = 1;
    public static final double H_SPEED = 0.10;
    public static final double V_SPEED = 0.25;
    public static final int PICKUP_DELAY = 10;
    // ---- config (common: read on server) --
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue
            NATURAL_CHANCE;
    public static final ForgeConfigSpec.DoubleValue
            BONUS_CHANCE;
    private static final int WEAPON_REROLLS = 3;
    private static final double SPREAD_DEG = 25;
    /**
     * Free blocks kept around doors.
     */
    private static final int DOOR_RADIUS = 6;

    static {
        ForgeConfigSpec.Builder b =
                new ForgeConfigSpec.Builder();
        b.push("chests");
        // Floor 1: 4-6 NORMAL rooms, each with
        // 2-4 pots (~55% to drop something).
        // A chest is worth 2-4 rewards, so
        // ~1 natural + ~1 bonus chest a floor.
        NATURAL_CHANCE = b.comment(
                        "Chance that a normal" +
                                " 1x1 combat " +
                                "room gets a " +
                                "natural " +
                                "chest when " +
                                "the dungeon " +
                                "is built.")
                .defineInRange(
                        "naturalChestChance",
                        0.2,
                        0.0, 1.0);
        BONUS_CHANCE = b.comment(
                        "Chance of a bonus " +
                                "chest when a" +
                                " combat room" +
                                " becomes " +
                                "cleared " +
                                "(evaluated " +
                                "once per " +
                                "room).")
                .defineInRange(
                        "bonusChestChance",
                        0.25,
                        0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private ChestRewards() {
    }

    private static double chance(
            ForgeConfigSpec.DoubleValue v,
            double def) {
        try {
            return v.get();
        } catch (
                IllegalStateException e) {
            // config not loaded yet
            return def;
        }
    }

    // ---- seeds ----------------------------

    /**
     * Loot seed of a dungeon chest.
     * source = "natural" or "bonus".
     */
    public static long seedFor(long dungeonSeed,
                               String source,
                               int roomId,
                               int chestIndex) {
        return seedFor(
                new WorldRandom(dungeonSeed),
                source, roomId, chestIndex);
    }

    /**
     * Same as above from the dungeon root
     * random (fork() only reads the root
     * seed, never its running state).
     */
    static long seedFor(WorldRandom root,
                        String source,
                        int roomId,
                        int chestIndex) {
        return root.fork("chest").fork(source)
                .at(FLOOR, roomId)
                .at(chestIndex, 0)
                .fork("loot").nextLong();
    }

    /**
     * Manually summoned chest without a seed:
     * world seed + block position, so the
     * same chest spot always gives the same
     * loot (documented fallback; never UUID
     * or time).
     */
    public static long fallbackSeed(
            ServerLevel level, BlockPos pos) {
        return new WorldRandom(level.getSeed())
                .fork("chest").fork("manual")
                .at(pos.getX(), pos.getZ())
                .at(pos.getY(), 0)
                .fork("loot").nextLong();
    }

    // ---- loot -----------------------------

    public static float luckOf(
            @Nullable ServerPlayer player) {
        if (player == null) return 0F;
        return clampLuck((float) (
                player.getAttributeValue(
                        ModAttributesRegistry.LCK.get())
                        - BASE_LUCK));
    }

    public static float clampLuck(float luck) {
        return Mth.clamp(luck, MIN_LUCK,
                MAX_LUCK);
    }

    public static int rolls(long lootSeed,
                            ChestEntity.Variant v) {
        WorldRandom r =
                new WorldRandom(lootSeed)
                        .fork("rolls");
        return v == ChestEntity.Variant.BONUS
                ? r.nextRange(3, 4)
                : r.nextRange(2, 3);
    }

    /**
     * All rewards of one chest. Pure function
     * of (loot tables, seed, variant, luck):
     * no level or world random is used.
     * Each roll gets its own seed, so a
     * replaced weapon roll never shifts the
     * other slots.
     */
    public static List<ItemStack> roll(
            ServerLevel level, long lootSeed,
            ChestEntity.Variant variant,
            float luck) {
        luck = clampLuck(luck);
        LootTable table = level.getServer()
                .getLootData()
                .getLootTable(LOOT);
        LootTable filler = level.getServer()
                .getLootData()
                .getLootTable(FILLER);
        WorldRandom base =
                new WorldRandom(lootSeed);
        List<ItemStack> out = new ArrayList<>();
        int weapons = 0;
        int n = rolls(lootSeed, variant);
        for (int slot = 0; slot < n; slot++) {
            List<ItemStack> got = List.of();
            for (int attempt = 0;
                 attempt <= WEAPON_REROLLS;
                 attempt++) {
                got = table.getRandomItems(
                        params(level, luck),
                        lootSeedOf(base.fork(
                                        "roll")
                                .at(slot,
                                        attempt)));
                if (weapons < MAX_WEAPONS ||
                        got.stream().noneMatch(
                                ChestRewards::isWeapon))
                    break;
            }
            if (weapons >= MAX_WEAPONS &&
                    got.stream().anyMatch(
                            ChestRewards::isWeapon))
                got = filler.getRandomItems(
                        params(level, luck),
                        lootSeedOf(base.fork(
                                        "filler")
                                .at(slot, 0)));
            for (ItemStack s : got) {
                if (s.isEmpty()) continue;
                if (isWeapon(s)) {
                    if (weapons >= MAX_WEAPONS)
                        continue;
                    weapons++;
                    wear(s, base.fork(
                                    "durability")
                            .at(slot, 0));
                }
                out.add(s);
            }
        }
        return out;
    }

    private static LootParams params(
            ServerLevel level, float luck) {
        return new LootParams.Builder(level)
                .withParameter(
                        LootContextParams.ORIGIN,
                        Vec3.ZERO)
                .withLuck(luck)
                .create(LootContextParamSets.CHEST);
    }

    /**
     * LootTable.getRandomItems(params, seed)
     * treats 0 as "no seed" and then uses the
     * level's random sequence; never pass 0.
     */
    private static long lootSeedOf(
            WorldRandom r) {
        long s = r.nextLong();
        return s != 0L ? s :
                0x9E3779B97F4A7C15L;
    }

    public static boolean isWeapon(
            ItemStack s) {
        return s.isDamageableItem();
    }

    /**
     * Remaining durability 10-25% of max,
     * at least 1. Luck is not involved.
     */
    static void wear(ItemStack s,
                     WorldRandom r) {
        int max = s.getMaxDamage();
        int lo = Math.max(1, (int) Math.ceil(
                max * MIN_DURABILITY));
        int hi = Math.max(lo, (int) Math.floor(
                max * MAX_DURABILITY));
        int remaining = r.nextRange(lo, hi);
        s.setDamageValue(max - remaining);
    }

    // ---- ejection -------------------------

    /**
     * Fan of items in front of the chest
     * (its facing), slight seeded jitter.
     */
    public static Vec3 ejectVelocity(
            long lootSeed, int index, int total,
            float yaw) {
        WorldRandom r =
                new WorldRandom(lootSeed)
                        .fork("eject")
                        .at(index, 0);
        double offset =
                (index - (total - 1) / 2.0)
                        * SPREAD_DEG
                        +
                        (r.nextDouble() - 0.5) *
                                10;
        double a = Math.toRadians(yaw + offset);
        double h = H_SPEED *
                (0.9 + r.nextDouble() * 0.2);
        return new Vec3(-Math.sin(a) * h,
                V_SPEED, Math.cos(a) * h);
    }

    // ---- spawning -------------------------

    public static @Nullable ChestEntity spawn(
            ServerLevel level, double x,
            double y,
            double z, float yaw, long seed,
            ChestEntity.Variant variant) {
        ChestEntity c =
                ModEntitiesRegistry.CHEST
                        .get().create(level);
        if (c == null) return null;
        c.moveTo(x, y, z, yaw, 0F);
        c.setYRot(yaw);
        c.setLoot(seed, variant);
        level.addFreshEntity(c);
        return c;
    }

    /**
     * Yaw (0/90/180/270) facing the room
     * center from local cell.
     */
    static float facingCenter(int lx, int lz,
                              int sizeX,
                              int sizeZ) {
        double dx = sizeX / 2.0 - (lx + 0.5);
        double dz = sizeZ / 2.0 - (lz + 0.5);
        if (Math.abs(dx) > Math.abs(dz))
            return dx > 0 ? 270F : 90F;
        return dz > 0 ? 0F : 180F;
    }

    /**
     * Natural chest cell for a NORMAL 1x1
     * room, or null. Uses its own stream, so
     * no other generation step shifts. The
     * cell hugs a wall or obstacle, stays
     * away from doors and is marked in the
     * mask (mobs and plants avoid it) only
     * if {@link RoomObstacles#check} still
     * passes (paths stay >= 2 wide).
     */
    static int @Nullable [] planNatural(
            WorldRandom world,
            DungeonLayout.Room room,
            boolean[][] mask,
            List<int[]> doors) {
        WorldRandom r = world.fork("chest")
                .fork("placement")
                .at(room.cx(), room.cz());
        if (!(r.nextDouble() < chance(
                NATURAL_CHANCE, 0.2)))
            return null;
        List<int[]> cand = new ArrayList<>();
        int n = RoomObstacles.SIZE;
        for (int x = 1; x < n - 1; x++)
            for (int z = 1; z < n - 1; z++) {
                if (mask[x][z] ||
                        nearDoor(x, z, doors))
                    continue;
                if (solid(mask, x + 1, z) ||
                        solid(mask, x - 1, z) ||
                        solid(mask, x, z + 1) ||
                        solid(mask, x, z - 1))
                    cand.add(new int[]{x, z});
            }
        while (!cand.isEmpty()) {
            int[] c = cand.remove(
                    r.nextInt(cand.size()));
            mask[c[0]][c[1]] = true;
            if (RoomObstacles.check(mask) ==
                    null)
                return c;
            mask[c[0]][c[1]] = false;
        }
        return null;
    }

    private static boolean solid(boolean[][] m,
                                 int x, int z) {
        int n = RoomObstacles.SIZE;
        return x <= 0 || z <= 0 || x >= n - 1 ||
                z >= n - 1 || m[x][z];
    }

    private static boolean nearDoor(int x,
                                    int z,
                                    List<int[]> doors) {
        for (int[] d : doors) {
            int dx = x - d[0], dz = z - d[1];
            if (dx * dx + dz * dz <
                    DOOR_RADIUS * DOOR_RADIUS)
                return true;
        }
        return false;
    }

    /**
     * Called by RoomCombat.clear (COMBAT ->
     * CLEARED). Evaluated once per room per
     * dungeon (persisted in DungeonSavedData),
     * so re-entry, reloads and rooms that were
     * never in combat never roll.
     */
    public static void onRoomCleared(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room) {
        DungeonSavedData data = view.data();
        if (!data.markBonusEvaluated(room.id()))
            return;
        if (!rollBonus(data.seed(), room.id()))
            return;
        BlockPos corner =
                DungeonBuilder.roomCorner(
                        view.origin(), room);
        int sx = room.cellsX() *
                RoomObstacles.SIZE;
        int sz = room.cellsZ() *
                RoomObstacles.SIZE;
        int[] cell = freeCell(level, corner, sx,
                sz, DungeonBuilder.doorPoints(
                        view.layout(), room,
                        view.origin()));
        if (cell == null) return;
        spawn(level,
                corner.getX() + cell[0] + 0.5,
                corner.getY() + 1,
                corner.getZ() + cell[1] + 0.5,
                facingCenter(cell[0], cell[1],
                        sx,
                        sz),
                seedFor(data.seed(), "bonus",
                        room.id(), 0),
                ChestEntity.Variant.BONUS);
    }

    public static boolean rollBonus(
            long dungeonSeed, int roomId) {
        return new WorldRandom(dungeonSeed)
                .fork("chest").fork("bonus")
                .at(FLOOR, roomId)
                .nextDouble() <
                chance(BONUS_CHANCE, 0.25);
    }

    /**
     * Nearest free floor cell to the room
     * center: two air blocks, away from
     * doors, no player/mob/prop inside.
     */
    static int @Nullable [] freeCell(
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
                            nearDoor(x, z,
                                    doors))
                        continue;
                    BlockPos p =
                            corner.offset(x, 1,
                                    z);
                    if (!level.getBlockState(p)
                            .isAir()
                            ||
                            !level.getBlockState(
                                            p.above())
                                    .isAir())
                        continue;
                    AABB box = new AABB(p,
                            p.offset(1, 2, 1));
                    if (!level.getEntities(
                                    (Entity) null, box,
                                    e -> !(e instanceof ItemEntity)
                                            &&
                                            !(e instanceof ExperienceOrb))
                            .isEmpty())
                        continue;
                    return new int[]{x, z};
                }
        return null;
    }
}
