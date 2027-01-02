package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Stairs down at the wall opposite the door
 * of the boss room. The run is won when
 * every living player has
 * walked down. Later they lead to the next
 * floor.
 * <p>
 * Places are given as seen from the door:
 * {@code ahead} blocks from the middle of
 * the room towards the far
 * wall, {@code right} blocks to the side. So
 * it works for every door side and room size.
 */
public final class BossExit {
    private static final int STEPS = 4;
    private static final int GATEWAY_HEIGHT = 4;
    /**
     * Blocks below the floor surface that
     * count as having left: two steps down.
     */
    private static final double DEPTH = 1.9;
    private static final int CHECK_INTERVAL = 5;
    private static final int FLAGS =
            Block.UPDATE_CLIENTS |
                    Block.UPDATE_KNOWN_SHAPE;

    private BossExit() {
    }

    /**
     * From the door towards the far wall.
     */
    static Direction ahead(DungeonView view,
                           DungeonLayout.Room room) {
        List<DungeonLayout.Exit> doors =
                view.layout().exitsOf(room);
        return switch (doors.isEmpty() ? 'S' :
                doors.get(0).side()) {
            case 'N' -> Direction.SOUTH;
            case 'E' -> Direction.WEST;
            case 'W' -> Direction.EAST;
            default -> Direction.NORTH;
        };
    }

    static Vec3 fromCenter(DungeonView view,
                           DungeonLayout.Room room,
                           double ahead,
                           double right) {
        Direction forward = ahead(view, room),
                side = forward.getClockWise();
        return DungeonBuilder.roomCenter(
                        view.origin(), room)
                .add(forward.getStepX() *
                                ahead +
                                side.getStepX() * right,
                        0,
                        forward.getStepZ() *
                                ahead +
                                side.getStepZ() *
                                        right);
    }

    /**
     * Distance from the middle to the cell
     * of a step; step 0 is the one at floor
     * level.
     */
    private static double stepAhead(
            DungeonView view,
            DungeonLayout.Room room, int step) {
        int cells =
                ahead(view, room).getAxis() ==
                        Direction.Axis.X ?
                        room.cellsX() :
                        room.cellsZ();
        return cells * RoomPreset.CELL / 2.0 -
                1.5 - (STEPS - 1 - step);
    }

    /**
     * The stairwell, from its bottom to the
     * ceiling of the room.
     */
    public static AABB area(DungeonView view,
                            DungeonLayout.Room room) {
        Vec3 near = fromCenter(view, room,
                stepAhead(view, room, 0) - 0.5,
                -1);
        Vec3 far = fromCenter(view, room,
                stepAhead(view, room,
                        STEPS - 1) + 0.5, 1);
        return new AABB(near.x, near.y - STEPS,
                near.z, far.x, near.y +
                RoomPreset.INTERIOR_HEIGHT,
                far.z);
    }

    /**
     * The stairwell and the gateway around it.
     */
    private static AABB builtArea(
            DungeonView view,
            DungeonLayout.Room room) {
        return area(view, room).inflate(1, 0,
                1);
    }

    /**
     * Nobody may fall in because the floor
     * opened under them.
     */
    static boolean canOpen(ServerLevel level,
                           DungeonView view,
                           DungeonLayout.Room room) {
        return BossReward.participants(level)
                .stream()
                .noneMatch(
                        p -> p.getBoundingBox()
                                .intersects(
                                        builtArea(
                                                view,
                                                room)));
    }

    static void open(ServerLevel level,
                     DungeonView view,
                     DungeonLayout.Room room) {
        rescueItems(level, view, room);
        for (int step = 0; step < STEPS; step++)
            carveStep(level, view, room, step);
        placeEnd(level, view, room);
        placeGateway(level, view, room);
        Vec3 at = fromCenter(view, room,
                stepAhead(view, room, 1), 0);
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.DEEPSLATE_BREAK,
                SoundSource.BLOCKS, 1.5F, 0.6F);
    }

    /**
     * Drops of the boss must not lie on the
     * stairs: fetching them would end the run.
     */
    private static void rescueItems(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room) {
        Vec3 safe = fromCenter(view, room,
                stepAhead(view, room, 0) - 1.5,
                0);
        for (ItemEntity item :
                level.getEntitiesOfClass(
                ItemEntity.class,
                        builtArea(view, room)))
            item.teleportTo(safe.x, safe.y,
                    safe.z);
    }

    /**
     * Four cells wide: wall, two stairs, wall.
     */
    private static void carveStep(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room, int step) {
        BlockState bricks =
                Blocks.STONE_BRICKS.defaultBlockState();
        // The high side of the stairs is
        // towards the door.
        BlockState stairs =
                Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(
                                StairBlock.FACING,
                                ahead(view,
                                        room).getOpposite());
        for (double right = -1.5; right <= 1.5;
             right++) {
            BlockPos floor =
                    BlockPos.containing(
                                    fromCenter(view,
                                            room,
                                            stepAhead(
                                                    view,
                                                    room,
                                                    step),
                                            right))
                            .below();
            boolean side = Math.abs(right) > 1;
            for (int down = 1;
                 side && down <= STEPS; down++)
                level.setBlock(
                        floor.below(down),
                        bricks, FLAGS);
            if (side) continue;
            for (int up = 2; up > -step; up--)
                level.setBlock(floor.above(up),
                        Blocks.AIR.defaultBlockState(),
                        FLAGS);
            level.setBlock(floor.below(step),
                    stairs, FLAGS);
            level.setBlock(
                    floor.below(step + 1),
                    bricks, FLAGS);
        }
    }

    /**
     * Over the first step, higher than the
     * pedestals: the stairs are a hole in the
     * floor and cannot be seen from the door.
     */
    private static void placeGateway(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room) {
        for (double right = -1.5; right <= 1.5;
             right++) {
            BlockPos floor =
                    BlockPos.containing(
                                    fromCenter(view,
                                            room,
                                            stepAhead(
                                                    view,
                                                    room,
                                                    0),
                                            right))
                            .below();
            boolean side = Math.abs(right) > 1;
            for (int up = 1;
                 side && up < GATEWAY_HEIGHT;
                 up++)
                level.setBlock(floor.above(up),
                        Blocks.STONE_BRICKS.defaultBlockState(),
                        FLAGS);
            level.setBlock(
                    floor.above(GATEWAY_HEIGHT),
                    Blocks.CHISELED_STONE_BRICKS.defaultBlockState(),
                    FLAGS);
            if (!side) level.setBlock(
                    floor.above(
                            GATEWAY_HEIGHT - 1),
                    Blocks.LANTERN.defaultBlockState()
                            .setValue(
                                    LanternBlock.HANGING,
                                    true),
                    FLAGS);
        }
    }

    /**
     * Wall under the far wall of the room,
     * and a torch on both sides above it.
     */
    private static void placeEnd(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room) {
        double wall = stepAhead(view, room,
                STEPS - 1) + 1;
        for (double right = -1.5; right <= 1.5;
             right++) {
            BlockPos floor =
                    BlockPos.containing(
                                    fromCenter(view,
                                            room, wall,
                                            right))
                            .below();
            for (int down = 1; down <= STEPS;
                 down++)
                level.setBlock(
                        floor.below(down),
                        Blocks.STONE_BRICKS.defaultBlockState(),
                        FLAGS);
            if (Math.abs(right) > 1)
                level.setBlock(
                        BlockPos.containing(
                                        fromCenter(view,
                                                room,
                                                wall -
                                                        1,
                                                right))
                                .above(),
                        Blocks.WALL_TORCH.defaultBlockState()
                                .setValue(
                                        WallTorchBlock.FACING,
                                        ahead(view,
                                                room).getOpposite()),
                        FLAGS);
        }
    }

    // ---------- Leaving ----------

    static void tick(ServerLevel level,
                     DungeonView view,
                     DungeonLayout.Room room) {
        if (level.getGameTime() %
                CHECK_INTERVAL != 0) return;
        List<ServerPlayer> party =
                BossReward.participants(level);
        List<ServerPlayer> gone = party.stream()
                .filter(p -> hasLeft(p, view,
                        room)).toList();
        if (gone.isEmpty()) return;
        if (gone.size() == party.size())
            RunEnd.win(level);
        else gone.forEach(
                p -> p.displayClientMessage(
                        Component.translatable(
                                "boss.susu609" +
                                        ".exit.waiting",
                                gone.size(),
                                party.size()),
                        true));
    }

    public static boolean hasLeft(
            ServerPlayer player,
            DungeonView view,
            DungeonLayout.Room room) {
        AABB area = area(view, room);
        double surface =
                DungeonBuilder.roomCenter(
                        view.origin(), room).y;
        return area.contains(
                player.position()) &&
                player.getY() <=
                        surface - DEPTH;
    }
}
