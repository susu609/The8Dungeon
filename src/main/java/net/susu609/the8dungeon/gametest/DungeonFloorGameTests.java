package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.init.ModBlocksRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.SignLintelBlock;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

import java.util.*;

@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class DungeonFloorGameTests {
    static String signature(DungeonLayout layout) {
        StringBuilder result = new StringBuilder(layout.rooms().toString()).append(layout.doors());
        for (DungeonLayout.Room room : layout.rooms()) {
            result.append(layout.roleOf(room)).append(':').append(layout.distanceFromStart(room));
        }
        return result.toString();
    }

    @GameTest(batch = "floor_layout", template = "empty")
    public static void floorLayoutsAcrossSeeds(GameTestHelper h) {
        for (long seed = 0; seed < 512; seed++) {
            DungeonLayout legacy = DungeonLayout.generate(new WorldRandom(seed), DungeonParams.FLOOR_1);
            DungeonLayout first = DungeonLayout.generate(seed, 1);
            DungeonLayout second = DungeonLayout.generate(seed, 2);
            h.assertTrue(signature(legacy).equals(signature(first)), "Floor 1 changed: " + seed);
            h.assertTrue(signature(second).equals(signature(DungeonLayout.generate(seed, 2))),
                    "Non-deterministic Floor 2: " + seed);
            h.assertTrue(!signature(first).equals(signature(second)), "Identical floors: " + seed);
            h.assertTrue(second.rooms().size() >= 12 && second.deadEndCount() >= 4
                            && second.doors().size() == second.rooms().size() - 1,
                    "Invalid Floor 2 structure: " + seed);
            Map<DungeonLayout.Role, Integer> count = new EnumMap<>(DungeonLayout.Role.class);
            for (DungeonLayout.Room room : second.rooms()) {
                h.assertTrue(second.distanceFromStart(room) >= 0, "Disconnected room: " + seed);
                count.merge(second.roleOf(room), 1, Integer::sum);
            }
            for (DungeonLayout.Role role : List.of(DungeonLayout.Role.START, DungeonLayout.Role.BOSS,
                    DungeonLayout.Role.TREASURE, DungeonLayout.Role.SHOP, DungeonLayout.Role.LIBRARY,
                    DungeonLayout.Role.ELITE)) {
                h.assertTrue(count.getOrDefault(role, 0) == 1, "Missing or duplicate " + role + ": " + seed);
            }
            h.assertTrue(count.getOrDefault(DungeonLayout.Role.MYSTERY, 0) == 2, "Mystery count: " + seed);
        }
        h.succeed();
    }

    @GameTest(batch = "floor_layout",
            template = "empty")
    public static void bossRoomIsLongDeadEnd(
            GameTestHelper h) {
        for (int floor = 1; floor <= 2; floor++)
            for (long seed = 0; seed < 512;
                 seed++) {
                DungeonLayout layout =
                        DungeonLayout.generate(
                                seed, floor);
                for (DungeonLayout.Room room
                        : layout.rooms()) {
                    boolean boss =
                            layout.roleOf(
                                    room) ==
                                    DungeonLayout.Role.BOSS;
                    int cells = room.cellsX() *
                            room.cellsZ();
                    String at =
                            " floor " + floor +
                                    " seed " +
                                    seed;
                    if (boss) h.assertTrue(
                            cells == 2 &&
                                    layout.degree(
                                            room.id()) ==
                                            1
                                    &&
                                    layout.distanceFromStart(
                                            room) >=
                                            2,
                            "Bad boss room:" +
                                    at);
                    else if (floor == 1)
                        h.assertTrue(cells == 1,
                                "Long room that is not the boss:" +
                                        at);
                }
            }
        h.succeed();
    }

    /**
     * Door on the short and on the long
     * wall, room along X and along Z.
     */
    @GameTest(batch = "floor_layout",
            template = "empty",
            timeoutTicks = 600)
    public static void bossRoomIsLitAndHasAWayDown(
            GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = new BlockPos(
                h.absolutePos(BlockPos.ZERO)
                        .getX() & ~15, 0,
                (h.absolutePos(BlockPos.ZERO)
                        .getZ() & ~15) + 16384);
        Set<String> shapes = new HashSet<>();
        for (long seed = 0;
             seed < 200 && shapes.size() < 4;
             seed++) {
            DungeonLayout layout =
                    DungeonLayout.generate(seed,
                            1);
            DungeonLayout.Room boss =
                    layout.rooms().stream()
                            .filter(r ->
                                    layout.roleOf(
                                            r) ==
                                            DungeonLayout.Role.BOSS)
                            .findFirst()
                            .orElseThrow();
            char side =
                    layout.exitsOf(boss).get(0).side();
            boolean alongX = boss.cellsX() == 2;
            boolean shortDoor = alongX ==
                    (side == 'E' ||
                            side == 'W');
            if (!shapes.add(
                    alongX + "/" + shortDoor))
                continue;
            DungeonBuilder.build(level, layout,
                    origin,
                    DungeonLayout.floorRandom(seed, 1));
            int torches = 0;
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                    DungeonBuilder.roomCorner(
                                    origin,
                                    boss)
                            .offset(1, 1, 1),
                    DungeonBuilder.roomCorner(
                                    origin,
                                    boss)
                            .offset(boss.cellsX() *
                                            16 - 2, 4,
                                    boss.cellsZ() *
                                            16 -
                                            2))) {
                var state = level.getBlockState(
                        pos);
                if (!state.is(
                        Blocks.WALL_TORCH) &&
                        !state.is(
                                ModBlocksRegistry.WALL_TORCH_OFF.get())) continue;
                torches++;
                h.assertTrue(
                        state.canSurvive(level,
                                pos),
                        "Torch without a " +
                                "wall, seed " + seed);
            }
            // 4 on the long walls + 2 at the
            // door, which takes the place of
            // one on a long wall
            h.assertTrue(torches ==
                            (shortDoor ? 6 : 5),
                    "Torches: " + torches +
                            ", seed " + seed);
            checkExit(h, new DungeonView(
                            new DungeonSavedData(),
                            layout, origin),
                    boss, seed);
        }
        h.assertTrue(shapes.size() == 4,
                "Shapes not covered: " + shapes);
        h.succeed();
    }

    /**
     * At the far short wall, in the cells of
     * no room, and closed all around.
     */
    private static void checkExit(
            GameTestHelper h, DungeonView view,
            DungeonLayout.Room boss,
            long seed) {
        var level = h.getLevel();
        BossExit.open(level, view, boss);
        AABB area = BossExit.area(view, boss);
        Direction in =
                BossExit.facing(view, boss);
        h.assertTrue((in.getAxis() ==
                        Direction.Axis.X) ==
                        (boss.cellsX() == 2),
                "Exit on a long wall, seed " +
                        seed);
        int stairs = 0;
        for (BlockPos pos :
                BlockPos.betweenClosed(
                BlockPos.containing(area.minX,
                        area.minY, area.minZ),
                BlockPos.containing(
                        area.maxX - 0.1,
                        area.maxY - 0.1,
                        area.maxZ - 0.1))) {
            h.assertTrue(view.roomAtChunk(
                            pos.getX() >> 4,
                            pos.getZ() >> 4) == null,
                    "Exit in a room, seed " +
                            seed);
            if (level.getBlockState(pos)
                    .is(Blocks.STONE_BRICK_STAIRS))
                stairs++;
            if (!overStairs(level, pos))
                continue;
            h.assertTrue(
                    level.getBlockState(pos)
                            .isAir(),
                    "Stairs blocked at " + pos);
            for (Direction side :
                    Direction.values()) {
                BlockPos next =
                        pos.relative(side);
                h.assertTrue((side == in &&
                                !area.contains(
                                        next.getCenter())) ||
                                overStairs(level,
                                        next) ||
                                !level.getBlockState(
                                        next).isAir(),
                        "Hole in the " +
                                "stairwell at" +
                                " " +
                                next +
                                ", seed " +
                                seed);
            }
        }
        h.assertTrue(stairs == 12,
                "Stairs: " + stairs +
                        ", seed " + seed);
    }

    private static boolean overStairs(
            ServerLevel level, BlockPos pos) {
        for (int down = 1; down <= 3; down++)
            if (level.getBlockState(
                            pos.below(down))
                    .is(Blocks.STONE_BRICK_STAIRS))
                return true;
        return false;
    }

    @GameTest(batch = "floor_layout", template = "empty")
    public static void floorCacheAndClientAgree(GameTestHelper h) {
        try {
            DungeonLayout first = DungeonService.layout(42L, 1);
            DungeonLayout second = DungeonService.layout(42L, 2);
            h.assertTrue(first.params() == DungeonParams.FLOOR_1 && second.params() == DungeonParams.FLOOR_2
                            && first != second && DungeonService.layout(42L, 2) == second,
                    "Cache must distinguish floor identity");
            h.assertTrue(signature(DungeonService.layout(42L, 1)).equals(signature(first)),
                    "Cache must recover the original Floor 1");
            DungeonClientState.apply(true, 42L, 2);
            h.assertTrue(DungeonClientState.floor() == 2
                            && signature(DungeonClientState.layout()).equals(signature(second)),
                    "Client/server Floor 2 mismatch");
            DungeonClientState.apply(true, 42L, 3);
            h.assertTrue(DungeonClientState.layout() == null && !DungeonClientState.ready(),
                    "Unsupported floor must not use Floor 1 as a fallback");
        } finally {
            DungeonClientState.apply(false, 0L, 0);
        }
        h.succeed();
    }

    @GameTest(batch = "floor_layout", template = "empty")
    public static void floorRewardSeedsDiffer(GameTestHelper h) {
        DungeonSavedData data = new DungeonSavedData();
        data.set(42L, 1);
        var first = RoomRewards.pendingOrResolve(data, 4, () -> 5);
        data.set(42L, 2);
        var second = RoomRewards.pendingOrResolve(data, 4, () -> 5);
        h.assertTrue(first != null && second != null && first.seed() == RoomRewards.rewardSeed(42L, 1, 4)
                        && second.seed() == RoomRewards.rewardSeed(42L, 2, 4) && first.seed() != second.seed(),
                "Reward seed must use the saved floor");
        h.succeed();
    }

    @GameTest(batch = "floor_layout", template = "empty", timeoutTicks = 600)
    public static void floorTwoBuildSmoke(GameTestHelper h) {
        long seed = 42L;
        DungeonLayout layout = DungeonLayout.generate(seed, 2);
        BlockPos origin = new BlockPos(h.absolutePos(BlockPos.ZERO).getX() & ~15, 0,
                (h.absolutePos(BlockPos.ZERO).getZ() & ~15) + 8192);
        var level = h.getLevel();
        DungeonBuilder.build(level, layout, origin, DungeonLayout.floorRandom(seed, 2));
        AABB area = new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + layout.params().gridW() * 16, origin.getY() + DungeonBuilder.totalHeight(),
                origin.getZ() + layout.params().gridD() * 16);
        h.assertTrue(level.getEntitiesOfClass(GateEntity.class, area).size() == layout.doors().size(),
                "Floor 2 gate count differs from layout");
        checkSigns(h, layout, origin);
        boolean longRoom = false;
        for (DungeonLayout.Room room : layout.rooms()) {
            BlockPos center = BlockPos.containing(DungeonBuilder.roomCenter(origin, room));
            var floor = level.getBlockState(center.below());
            boolean expectedFloor = floor.is(Blocks.STONE)
                    || (layout.roleOf(room) == DungeonLayout.Role.SHOP && floor.is(Blocks.DARK_OAK_PLANKS));
            h.assertTrue(expectedFloor, "Wrong floor material in room " + room.id() + ": " + floor);
            longRoom |= room.cellsX() * room.cellsZ() == 2;
        }
        h.assertTrue(longRoom, "Fixture must include a 16x32 room");
        h.succeed();
    }

    /**
     * They hang outside the zone that
     * obstacles and plants leave free at a
     * door.
     */
    @GameTest(batch = "floor_layout",
            template = "empty",
            timeoutTicks = 600)
    public static void signedDoorsKeepTheirTorches(
            GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = new BlockPos(
                h.absolutePos(BlockPos.ZERO)
                        .getX() & ~15, 0,
                (h.absolutePos(BlockPos.ZERO)
                        .getZ() & ~15) + 12288);
        for (long seed = 1; seed <= 8; seed++) {
            DungeonLayout layout =
                    DungeonLayout.generate(seed,
                            1);
            DungeonBuilder.build(level, layout,
                    origin,
                    DungeonLayout.floorRandom(
                            seed, 1));
            AABB area = new AABB(
                    origin).expandTowards(
                    layout.params().gridW() *
                            16,
                    DungeonBuilder.totalHeight(),
                    layout.params().gridD() *
                            16);
            for (GateEntity gate :
                    level.getEntitiesOfClass(
                    GateEntity.class, area)) {
                var around =
                        BlockPos.betweenClosedStream(
                                        gate.getBoundingBox()
                                                .inflate(
                                                        3,
                                                        1,
                                                        3))
                                .map(BlockPos::immutable)
                                .toList();
                if (around.stream().noneMatch(
                        p -> isWholeSign(level,
                                p))) continue;
                long torches =
                        around.stream().filter(
                                        p -> level.getBlockState(
                                                        p)
                                                .getBlock() instanceof WallTorchBlock)
                                .count();
                h.assertTrue(torches == 4,
                        "Seed " + seed + ": " +
                                torches +
                                " torches at " +
                                "a door with " +
                                "a sign");
            }
        }
        h.succeed();
    }

    /**
     * Every door of a special room shows
     * that room's sign, and only on the
     * other side.
     */
    private static void checkSigns(
            GameTestHelper h,
            DungeonLayout layout,
            BlockPos origin) {
        var level = h.getLevel();
        BlockPos lintels = origin.above(4);
        long expected = 0, signs = 0, stones =
                0;
        for (DungeonLayout.Room room :
                layout.rooms())
            if (ModBlocksRegistry.LINTELS.containsKey(
                    layout.roleOf(room)))
                expected += layout.exitsOf(room)
                        .size();
        for (BlockPos p :
                BlockPos.betweenClosed(
                lintels,
                lintels.offset(layout.params()
                                .gridW() * 16
                        , 0,
                        layout.params()
                                .gridD() *
                                16))) {
            if (level.getBlockState(p)
                    .is(ModBlocksRegistry.DRESSED_STONE.get()))
                stones++;
            if (!isWholeSign(level, p))
                continue;
            signs++;
            var state = level.getBlockState(p);
            BlockPos behind = p.relative(
                            state.getValue(
                                            SignLintelBlock.FACING)
                                    .getOpposite())
                    .subtract(origin);
            var role = layout.roleOf(
                    layout.roomAt(
                            behind.getX() >> 4,
                            behind.getZ() >>
                                    4));
            h.assertTrue(
                    ModBlocksRegistry.LINTELS.containsKey(
                            role)
                            && state.is(
                            ModBlocksRegistry.LINTELS.get(
                                            role)
                                    .get()),
                    "Wrong sign on the door " +
                            "of a " +
                            role);
        }
        h.assertTrue(expected > 0 &&
                        signs == expected &&
                        stones == 2 * signs,
                "Doors with a sign: " + signs +
                        ", expected " +
                        expected);
    }

    /**
     * The left half at pos, the right half
     * beside it, both seen from the room.
     */
    private static boolean isWholeSign(
            net.minecraft.server.level.ServerLevel level,
            BlockPos pos) {
        var left = level.getBlockState(pos);
        if (!(left.getBlock() instanceof SignLintelBlock)
                || left.getValue(
                SignLintelBlock.SIDE) !=
                DoorHingeSide.LEFT)
            return false;
        var facing = left.getValue(
                SignLintelBlock.FACING);
        return level.getBlockState(
                pos.relative(facing)).isAir()
                && level.getBlockState(
                pos.relative(
                        facing.getCounterClockWise()))
                == left.setValue(
                SignLintelBlock.SIDE,
                DoorHingeSide.RIGHT);
    }
}
