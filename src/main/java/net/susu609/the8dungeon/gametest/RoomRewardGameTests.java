package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;
import net.susu609.the8dungeon.dungeon.RoomRewards.Kind;
import net.susu609.the8dungeon.dungeon.RoomRewards.Pending;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;

import java.util.List;

/**
 * Room clear reward GameTests. Run:
 * sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class RoomRewardGameTests {

    private static final double EPS = 1e-9;
    /**
     * Fake room size for placement tests.
     */
    private static final int ROOM = 8;

    private static void near(GameTestHelper h,
                             double got,
                             double want,
                             String what) {
        if (Math.abs(got - want) > EPS)
            h.fail(what + " " + got + " != " +
                    want);
    }

    @GameTest(template = "empty")
    public static void distributionTable(
            GameTestHelper h) {
        // rows: LCK, gold, bread, heal, chest
        double[][] t = {
                {0, 47.5, 26.5, 12, 4},
                {5, 45, 25, 15, 5},
                {10, 42.5, 23.5, 18, 6},
                {15, 40, 22, 21, 7},
                {20, 37.5, 20.5, 24, 8},
                {99, 37.5, 20.5, 24, 8}};
        for (double[] r : t) {
            double[] w = RoomRewards.weights(
                    RoomRewards.effectiveLuck(
                            r[0]));
            for (int i = 0; i < 4; i++)
                near(h, w[i], r[i + 1],
                        "LCK " + r[0] +
                                " kind " + i);
            near(h, w[4], 10, "empty");
        }
        for (double lck = -50; lck <= 100;
             lck += 0.25) {
            double[] w = RoomRewards.weights(
                    RoomRewards.effectiveLuck(
                            lck));
            double sum = 0;
            for (double v : w) {
                if (v < 0) h.fail("negative");
                sum += v;
            }
            near(h, sum, 100, "sum at " + lck);
            if (w[3] < 4 - EPS ||
                    w[3] > 8 + EPS)
                h.fail("chest " + w[3]);
            near(h, w[4], 10,
                    "empty at " + lck);
        }
        for (double bad : new double[]{
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY})
            near(h, RoomRewards.effectiveLuck(
                            bad),
                    0, "non-finite LCK");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void selectionBoundaries(
            GameTestHelper h) {
        float l = 0F;   // LCK 5
        Object[][] c = {
                {0.0, Kind.GOLD},
                {44.999, Kind.GOLD},
                {45.0, Kind.FOOD},
                {69.999, Kind.FOOD},
                {70.0, Kind.RECOVERY},
                {84.999, Kind.RECOVERY},
                {85.0, Kind.CHEST},
                {89.999, Kind.CHEST},
                {90.0, Kind.EMPTY},
                {99.999, Kind.EMPTY}};
        for (Object[] r : c)
            if (RoomRewards.select(
                    (double) r[0], l)
                    != r[1])
                h.fail("roll " + r[0]);
        h.succeed();
    }

    @GameTest(template = "empty",
            timeoutTicks = 200)
    public static void sampledRatesAndGold(
            GameTestHelper h) {
        int n = 40000;
        int[] got = new int[5];
        for (int i = 0; i < n; i++) {
            Pending p = RoomRewards.resolve(
                    RoomRewards.rewardSeed(77L,
                            1, i),
                    0F);
            got[p.kind().ordinal()]++;
            int want = switch (p.kind()) {
                case GOLD -> -1;
                case EMPTY -> 0;
                default -> 1;
            };
            if (want == -1 ? p.count() < 1 ||
                    p.count() > 4 :
                    p.count() != want)
                h.fail("count " + p);
            if (!RoomRewards.stack(p)
                    .isEmpty() &&
                    RoomRewards.stack(p)
                            .getCount()
                            != p.count())
                h.fail("stack count " + p);
        }
        double[] w = RoomRewards.weights(0F);
        for (int k = 0; k < 5; k++)
            if (Math.abs(
                    got[k] * 100.0 / n - w[k])
                    > 1.0)
                h.fail("rate " +
                        Kind.values()[k] +
                        " " +
                        got[k] * 100.0 / n);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void itemStacks(
            GameTestHelper h) {
        ItemStack heal = RoomRewards.stack(
                new Pending(Kind.RECOVERY, 1, 0,
                        1));
        if (!heal.is(Items.POTION) ||
                PotionUtils.getPotion(heal) !=
                        Potions.HEALING)
            h.fail("not Healing I");
        if (!RoomRewards.stack(new Pending(
                        Kind.FOOD, 1, 0, 1))
                .is(Items.BREAD))
            h.fail("bread");
        if (RoomRewards.stack(new Pending(
                        Kind.GOLD, 3, 0, 1))
                .getCount() != 3)
            h.fail("gold");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void deterministicSeeds(
            GameTestHelper h) {
        long a = RoomRewards.rewardSeed(9L, 1,
                3);
        // unrelated RNG use does not matter
        new WorldRandom(9L).fork("chest")
                .nextLong();
        ChestRewards.seedFor(9L, "natural", 3,
                0);
        if (a != RoomRewards.rewardSeed(9L, 1,
                3))
            h.fail("seed changed");
        if (a == RoomRewards.rewardSeed(9L, 2,
                3))
            h.fail("floors collide");
        if (a == RoomRewards.rewardSeed(9L, 1,
                4))
            h.fail("rooms collide");
        if (RoomRewards.chestSeed(a) ==
                ChestRewards.seedFor(9L,
                        "natural",
                        3, 0))
            h.fail("chest seed collides");
        if (!RoomRewards.resolve(a, 2F).equals(
                RoomRewards.resolve(a, 2F)))
            h.fail("resolve not pure");
        // clear order: 3 then 5 vs 5 then 3
        DungeonSavedData d1 = data(), d2 =
                data();
        Pending x3 =
                RoomRewards.pendingOrResolve(
                        d1, 3, () -> 7);
        Pending x5 =
                RoomRewards.pendingOrResolve(
                        d1, 5, () -> 7);
        Pending y5 =
                RoomRewards.pendingOrResolve(
                        d2, 5, () -> 7);
        Pending y3 =
                RoomRewards.pendingOrResolve(
                        d2, 3, () -> 7);
        if (!x3.equals(y3) || !x5.equals(y5))
            h.fail("order changes rewards");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sharedLuckPolicy(
            GameTestHelper h) {
        near(h, RoomRewards.averageLck(
                        new double[0]), 5,
                "no players");
        double a = RoomRewards.averageLck(
                new double[]{3, 10, 8.5});
        double b = RoomRewards.averageLck(
                new double[]{8.5, 3, 10});
        if (a != b) h.fail("order dependent");
        near(h, RoomRewards.averageLck(
                        new double[]{Double.NaN, 9}),
                7, "NaN player");
        h.succeed();
    }

    private static DungeonSavedData data() {
        DungeonSavedData d =
                new DungeonSavedData();
        d.set(123L);
        return d;
    }

    @GameTest(template = "empty")
    public static void lifecycleOnceAndPersisted(
            GameTestHelper h) {
        DungeonSavedData d = data();
        Pending p =
                RoomRewards.pendingOrResolve(
                        d, 4, () -> 5);
        // second clear call (or LCK change)
        // returns the stored selection
        Pending again = RoomRewards
                .pendingOrResolve(d, 4,
                        () -> 20);
        if (p == null || !p.equals(again))
            h.fail("rerolled pending");
        // reload keeps the pending reward
        DungeonSavedData back = DungeonSavedData
                .load(d.save(
                        new CompoundTag()));
        if (!p.equals(back.rewardPending(4)))
            h.fail("pending not saved: " +
                    back.rewardPending(4));
        back.completeReward(4);
        if (RoomRewards.pendingOrResolve(back,
                4,
                () -> 5) != null)
            h.fail("completed room resolved " +
                    "again");
        DungeonSavedData back2 =
                DungeonSavedData
                        .load(back.save(
                                new CompoundTag()));
        if (!back2.rewardDone(4) ||
                back2.rewardPending(4) != null)
            h.fail("done not saved");
        // new dungeon resets everything
        back2.set(456L);
        if (back2.rewardDone(4) ||
                back2.hasPendingRewards())
            h.fail("reset kept state");
        // old saves: bonus_rooms count as done,
        // so no retroactive second roll
        CompoundTag legacy = data()
                .save(new CompoundTag());
        legacy.remove("reward_done");
        legacy.putIntArray("bonus_rooms",
                new int[]{2});
        if (RoomRewards.pendingOrResolve(
                DungeonSavedData.load(legacy),
                2,
                () -> 5) != null)
            h.fail("legacy room rewarded " +
                    "again");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "floor_state")
    public static void floorStateMigratesAndResets(GameTestHelper h) {
        DungeonSavedData old = data();
        old.setState(4, RoomState.CLEARED);
        old.completeReward(4);
        Pending pending = RoomRewards.pendingOrResolve(old, 5, () -> 5);
        CompoundTag legacy = old.save(new CompoundTag());
        legacy.remove("floor");
        DungeonSavedData restored = DungeonSavedData.load(legacy);
        h.assertTrue(restored.floor() == 1 && restored.seed() == 123L,
                "legacy save must remain Floor 1");
        h.assertTrue(restored.state(4) == RoomState.CLEARED && restored.rewardDone(4)
                        && pending.equals(restored.rewardPending(5)),
                "migration must preserve room and reward state");

        restored.set(123L, 2);
        h.assertTrue(restored.floor() == 2 && restored.state(4) == RoomState.HIDDEN
                        && !restored.rewardDone(4) && !restored.hasPendingRewards(),
                "new floor must not inherit old room or reward state");
        restored.setState(1, RoomState.COMBAT);
        DungeonSavedData roundTrip = DungeonSavedData.load(restored.save(new CompoundTag()));
        h.assertTrue(roundTrip.present() && roundTrip.floor() == 2 && roundTrip.seed() == 123L
                        && roundTrip.state(1) == RoomState.COMBAT,
                "saved floor identity and state must survive reload");
        try {
            roundTrip.set(999L, 0);
            h.fail("invalid floor accepted");
        } catch (IllegalArgumentException expected) {
            h.assertTrue(roundTrip.floor() == 2 && roundTrip.seed() == 123L
                            && roundTrip.state(1) == RoomState.COMBAT,
                    "invalid floor must not mutate state");
        }
        roundTrip.set(789L);
        h.assertTrue(roundTrip.floor() == 1 && roundTrip.state(1) == RoomState.HIDDEN,
                "new dungeon must start at Floor 1");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void eligibleRoles(
            GameTestHelper h) {
        for (Role r : Role.values())
            if (RoomRewards.eligible(r) !=
                    (r == Role.NORMAL ||
                            r == Role.ELITE))
                h.fail("role " + r);
        h.succeed();
    }

    /**
     * Stone floor ROOM x ROOM at y=0, air
     * above.
     */
    private static BlockPos room(
            GameTestHelper h) {
        for (int x = 0; x < ROOM; x++)
            for (int z = 0; z < ROOM; z++) {
                h.setBlock(
                        new BlockPos(x, 0, z),
                        Blocks.STONE);
                h.setBlock(
                        new BlockPos(x, 1, z),
                        Blocks.AIR);
                h.setBlock(
                        new BlockPos(x, 2, z),
                        Blocks.AIR);
            }
        return h.absolutePos(BlockPos.ZERO);
    }

    @GameTest(template = "empty")
    public static void placementCenterAndFallback(
            GameTestHelper h) {
        BlockPos c = room(h);
        var level = h.getLevel();
        int[] a = RoomRewards.freeCell(level, c,
                ROOM, ROOM, List.of());
        if (a == null || a[0] != ROOM / 2 ||
                a[1] != ROOM / 2)
            h.fail("not centered");
        h.setBlock(new BlockPos(ROOM / 2, 1,
                ROOM / 2), Blocks.COBBLESTONE);
        int[] b = RoomRewards.freeCell(level, c,
                ROOM, ROOM, List.of());
        if (b == null || (b[0] == a[0] &&
                b[1] == a[1]) || b[0] < 2 ||
                b[1] < 2 || b[0] > ROOM - 3 ||
                b[1] > ROOM - 3)
            h.fail("bad fallback");
        // existing chest blocks its cell
        ChestRewards.spawn(level,
                c.getX() + b[0] + 0.5,
                c.getY() + 1,
                c.getZ() + b[1] + 0.5, 0F, 1L,
                ChestEntity.Variant.NATURAL);
        int[] d = RoomRewards.freeCell(level, c,
                ROOM, ROOM, List.of());
        if (d == null || (d[0] == b[0] &&
                d[1] == b[1]))
            h.fail("overlaps chest");
        // door at the wall: cells near it
        // skipped
        int[] door = {ROOM / 2, 0};
        int[] e = RoomRewards.freeCell(level, c,
                ROOM, ROOM, List.of(door));
        if (e != null) {
            int dx = e[0] - door[0],
                    dz = e[1] - door[1];
            if (dx * dx + dz * dz < 36)
                h.fail("blocks gate");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spawnItemAndChest(
            GameTestHelper h) {
        BlockPos c = room(h);
        var level = h.getLevel();
        Pending gold = new Pending(Kind.GOLD, 3,
                0F, 11L);
        if (!RoomRewards.spawn(level, c, ROOM,
                ROOM, List.of(), gold))
            h.fail("gold not spawned");
        if (level.getEntitiesOfClass(
                        ItemEntity.class,
                        new AABB(c).inflate(ROOM))
                .stream()
                .noneMatch(e -> e.getTags()
                        .contains(
                                RoomRewards.tagOf(
                                        gold))))
            h.fail("reward tag missing");
        AABB box = new AABB(c,
                c.offset(ROOM, 4, ROOM));
        List<ItemEntity> items = level
                .getEntitiesOfClass(
                        ItemEntity.class,
                        box);
        if (items.size() != 1 || items.get(0)
                .getItem().getCount() != 3)
            h.fail("gold must be one stack of" +
                    " 3: "
                    + items.stream().map(i ->
                            i.getItem() + "@" +
                                    i.blockPosition())
                    .toList());
        h.runAfterDelay(20, () -> {
            for (ItemEntity i : level
                    .getEntitiesOfClass(
                            ItemEntity.class,
                            box)) {
                double dx = i.getX() -
                        (c.getX() + ROOM / 2 +
                                0.5),
                        dz = i.getZ() -
                                (c.getZ() +
                                        ROOM / 2
                                        + 0.5);
                if (dx * dx + dz * dz >
                        1.5 * 1.5)
                    h.fail("item scattered " +
                            Math.sqrt(dx * dx +
                                    dz * dz));
            }
            for (ItemEntity i : level
                    .getEntitiesOfClass(
                            ItemEntity.class,
                            box))
                i.discard();
            Pending chest =
                    new Pending(Kind.CHEST, 1,
                            0F, 12L);
            if (!RoomRewards.spawn(level, c,
                    ROOM,
                    ROOM, List.of(), chest))
                h.fail("chest not spawned");
            List<ChestEntity> chests = level
                    .getEntitiesOfClass(
                            ChestEntity.class,
                            box);
            if (chests.size() != 1)
                h.fail("chests " +
                        chests.size());
            ChestEntity ch = chests.get(0);
            if (ch.variant() !=
                    ChestEntity.Variant.BONUS
                    || ch.state() !=
                    ChestEntity.State.CLOSED ||
                    ch.lootSeed() !=
                            RoomRewards.chestSeed(
                                    12L))
                h.fail("chest config");
            if (!RoomRewards.spawn(level, c,
                    ROOM,
                    ROOM, List.of(),
                    new Pending(
                            Kind.EMPTY, 0, 0F,
                            13L)))
                h.fail("EMPTY must complete");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void failedSpawnStaysPending(
            GameTestHelper h) {
        BlockPos c = room(h);
        for (int x = 0; x < ROOM; x++)
            for (int z = 0; z < ROOM; z++)
                h.setBlock(
                        new BlockPos(x, 1, z),
                        Blocks.COBBLESTONE);
        DungeonSavedData d = data();
        Pending p =
                new Pending(Kind.CHEST, 1, 0F,
                        5L);
        d.setRewardPending(1, p);
        if (RoomRewards.spawn(h.getLevel(), c,
                ROOM,
                ROOM, List.of(), p))
            h.fail("spawned into a full room");
        if (!p.equals(
                RoomRewards.pendingOrResolve(
                        d, 1, () -> 5)))
            h.fail("pending lost or rerolled");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void placementSkipsHazards(
            GameTestHelper h) {
        BlockPos c = room(h);
        h.setBlock(new BlockPos(ROOM / 2, 0,
                ROOM / 2), Blocks.MAGMA_BLOCK);
        h.setBlock(new BlockPos(ROOM / 2 - 1, 1,
                ROOM / 2), Blocks.FIRE);
        int[] a = RoomRewards.freeCell(
                h.getLevel(), c, ROOM, ROOM,
                List.of());
        if (a == null) h.fail("no cell");
        BlockPos p = c.offset(a[0], 0, a[1]);
        if (h.getLevel().getBlockState(p)
                .is(Blocks.MAGMA_BLOCK))
            h.fail("on magma");
        if (Math.abs(a[0] - (ROOM / 2 - 1)) <= 1
                &&
                Math.abs(a[1] - ROOM / 2) <= 1)
            h.fail("next to fire " + a[0] +
                    "," +
                    a[1]);
        h.succeed();
    }

    /**
     * Builds a real floor-1 dungeon (seeds
     * 1..3) far from the other tests and
     * checks every eligible room's reward
     * cell: inside the interior, away from
     * doors, chest box free of blocks.
     */
    @GameTest(template = "empty",
            timeoutTicks = 600)
    public static void placementInRealRooms(
            GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = new BlockPos(
                h.absolutePos(BlockPos.ZERO)
                        .getX()
                        & ~15, 0,
                (h.absolutePos(BlockPos.ZERO)
                        .getZ()
                        & ~15) + 4096);
        for (long seed = 1; seed <= 3; seed++) {
            WorldRandom w =
                    new WorldRandom(seed);
            DungeonLayout layout = DungeonLayout
                    .generate(w,
                            DungeonParams.FLOOR_1);
            DungeonBuilder.build(level, layout,
                    origin, w);
            for (DungeonLayout.Room room :
                    layout.rooms()) {
                if (!RoomRewards.eligible(
                        layout.roleOf(room)))
                    continue;
                // build() places mobs; clear
                // them like a finished fight.
                level.getEntitiesOfClass(
                                Mob.class,
                                DungeonBuilder.roomBox(
                                        origin, room))
                        .forEach(
                                net.minecraft.world.entity.Entity::discard);
                int[] cell =
                        RoomRewards.freeCell(
                                level, layout,
                                origin, room);
                String at = "seed " + seed +
                        " room " + room.id();
                if (cell == null) {
                    h.fail("no cell " + at);
                    return;
                }
                int sx = room.cellsX() * 16,
                        sz = room.cellsZ() * 16;
                if (cell[0] < 2 ||
                        cell[1] < 2 ||
                        cell[0] > sx - 3 ||
                        cell[1] > sz - 3)
                    h.fail("outside " + at);
                BlockPos corner = DungeonBuilder
                        .roomCorner(origin,
                                room);
                double x =
                        corner.getX() + cell[0]
                                + 0.5, y =
                        corner.getY() + 1,
                        z = corner.getZ() +
                                cell[1]
                                + 0.5;
                AABB chest =
                        ModEntitiesRegistry.CHEST
                                .get()
                                .getDimensions()
                                .makeBoundingBox(
                                        x, y,
                                        z);
                if (!level.noCollision(chest))
                    h.fail("chest collides " +
                            at);
                Vec3 mid = new Vec3(x, y, z);
                for (DungeonLayout.Door d :
                        layout.doors()) {
                    if (d.a() != room.id() &&
                            d.b() != room.id())
                        continue;
                    Vec3 dc = DungeonBuilder
                            .doorCenter(d,
                                    origin);
                    if (Math.hypot(dc.x - mid.x,
                            dc.z - mid.z) < 5)
                        h.fail("near gate " +
                                at);
                }
            }
        }
        h.succeed();
    }
}
