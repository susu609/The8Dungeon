package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The way down after the boss: the wall opens
 * at a place for a door that has none, and
 * stairs lead down behind it. The run is won
 * when every living player has walked down.
 * Later they lead to the next floor.
 */
public final class BossExit {
    private static final int STEPS = 6;
    private static final int HEIGHT = 3;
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
     * The free place farthest from the door.
     * Nothing is built behind it: the boss room
     * touches only the room it was attached to.
     */
    private static Slot slot(DungeonView view,
                             DungeonLayout.Room room) {
        Vec3 door =
                view.layout().doors().stream()
                        .filter(d ->
                                d.oppositeRoom(
                                        room.id()) >=
                                        0)
                        .findFirst()
                        .map(d -> DungeonBuilder.doorCenter(
                                d,
                                view.origin()))
                        .orElseThrow();
        Slot best = null;
        for (int x = room.cx(); x < room.cx() +
                room.cellsX(); x++)
            for (int z = room.cz();
                 z < room.cz() +
                         room.cellsZ(); z++)
                for (Direction out :
                        Direction.Plane.HORIZONTAL) {
                    if (view.layout().roomAt(
                            x + out.getStepX(),
                            z +
                                    out.getStepZ()) !=
                            null) continue;
                    Slot slot = new Slot(
                            view.origin()
                                    .offset(
                                            x *
                                                    RoomPreset.CELL,
                                            0,
                                            z *
                                                    RoomPreset.CELL),
                            out);
                    if (best == null ||
                            slot.at(0, 0)
                                    .distanceToSqr(
                                            door) >
                                    best.at(0,
                                                    0)
                                            .distanceToSqr(
                                                    door))
                        best = slot;
                }
        if (best == null)
            throw new IllegalStateException(
                    "No free wall in the boss" +
                            " room");
        return best;
    }

    /**
     * The air of the stairwell behind the wall.
     */
    public static AABB area(DungeonView view,
                            DungeonLayout.Room room) {
        Slot slot = slot(view, room);
        Vec3 near = slot.at(0.5, -1),
                far = slot.at(STEPS + 0.5, 1);
        return new AABB(near.x, near.y - STEPS,
                near.z, far.x, near.y + HEIGHT,
                far.z);
    }

    /**
     * Into the room, out of the exit.
     */
    public static Direction facing(
            DungeonView view,
            DungeonLayout.Room room) {
        return slot(view, room).out()
                .getOpposite();
    }

    public static void open(ServerLevel level,
                     DungeonView view,
                            DungeonLayout.Room room) {
        Slot slot = slot(view, room);
        // Behind the wall first, so that it
        // never opens into the void.
        for (int step = 0; step <= STEPS;
             step++)
            buildStep(level, slot, step);
        openWall(level, slot);
        placeTorches(level, slot);
        effects(level, slot);
    }

    /**
     * Four cells wide: wall, two stairs, wall.
     * The ceiling goes down with the stairs.
     * The
     * step after the last one is the end wall.
     */
    private static void buildStep(
            ServerLevel level, Slot slot,
            int step) {
        BlockState bricks =
                Blocks.STONE_BRICKS.defaultBlockState();
        // The high side is towards the room.
        BlockState stairs =
                Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(
                                StairBlock.FACING,
                                slot.out()
                                        .getOpposite());
        for (double right = -1.5; right <= 1.5;
             right++) {
            BlockPos tread =
                    slot.floor(step + 1,
                            right).below(step);
            boolean solid = step == STEPS ||
                    Math.abs(right) > 1;
            for (int up = -1; up <= HEIGHT + 1;
                 up++) {
                BlockState state = solid ||
                        up < 0 || up > HEIGHT ?
                        bricks :
                        up == 0 ? stairs :
                                Blocks.AIR.defaultBlockState();
                level.setBlock(tread.above(up),
                        state, FLAGS);
            }
        }
    }

    /**
     * As wide and high as a door.
     */
    private static void openWall(
            ServerLevel level, Slot slot) {
        for (double right : new double[]{-0.5,
                0.5})
            for (int up = 1; up <= HEIGHT; up++)
                level.setBlock(
                        slot.floor(0, right)
                                .above(up),
                        Blocks.AIR.defaultBlockState(),
                        FLAGS);
        SignedDoor.plainFrame(level,
                slot.cell(),
                slot.out().getOpposite(),
                slot.wall());
    }

    /**
     * Where the torches of a door with a frame
     * hang, always lit.
     */
    private static void placeTorches(
            ServerLevel level, Slot slot) {
        double side =
                1.5 + SignedDoor.TORCH_GAP;
        for (double right : new double[]{-side,
                side})
            level.setBlock(slot.floor(-1, right)
                            .above(2 +
                                    SignedDoor.TORCH_RISE),
                    Blocks.WALL_TORCH.defaultBlockState()
                            .setValue(
                                    WallTorchBlock.FACING,
                                    slot.out()
                                            .getOpposite()),
                    FLAGS);
    }

    private static void effects(
            ServerLevel level, Slot slot) {
        Vec3 at = slot.at(-0.5, 0);
        level.sendParticles(
                new BlockParticleOption(
                        ParticleTypes.BLOCK,
                        Blocks.STONE_BRICKS.defaultBlockState()),
                at.x, at.y + 1.5, at.z, 80, 0.6,
                0.9, 0.6, 0.05);
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.DEEPSLATE_BREAK,
                SoundSource.BLOCKS, 1.5F, 0.6F);
    }

    /**
     * Place for a door on a wall of the room.
     *
     * @param cell lowest corner of the grid
     *             cell
     * @param out  through the wall, away from
     *             the room
     */
    private record Slot(BlockPos cell,
                        Direction out) {
        /**
         * Position of the wall in the cell.
         */
        int wall() {
            return out.getAxisDirection() ==
                    Direction.AxisDirection.POSITIVE ?
                    DungeonBuilder.WALL_A : 0;
        }

        /**
         * On the floor, ahead blocks behind the
         * wall and right blocks beside the
         * middle of the opening.
         */
        Vec3 at(double ahead, double right) {
            Direction side = out.getClockWise();
            boolean x = out.getAxis() ==
                    Direction.Axis.X;
            return new Vec3(cell.getX() +
                    (x ? wall() + 0.5 :
                            DungeonBuilder.DOOR_HI),
                    cell.getY() + 1,
                    cell.getZ() +
                            (x ?
                                    DungeonBuilder.DOOR_HI :
                                    wall() +
                                            0.5))
                    .add(out.getStepX() *
                                    ahead +
                                    side.getStepX() *
                                            right, 0,
                            out.getStepZ() *
                                    ahead +
                                    side.getStepZ() *
                                            right);
        }

        /**
         * The floor block there.
         */
        BlockPos floor(double ahead,
                       double right) {
            return BlockPos.containing(
                    at(ahead, right)).below();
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
