package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.init.ModBlocksRegistry;
import net.susu609.the8dungeon.world.level.block.SignLintelBlock;
import org.jetbrains.annotations.Nullable;

/**
 * A plain stone frame, flush with the wall,
 * around the door of a special room, with the
 * map icon of that room on the lintel. Only on
 * the side of the other room: it tells what
 * waits before the door opens. Two special
 * rooms side by side: a frame on each side.
 */
final class SignedDoor {
    /**
     * How far the torches move from their
     * usual place beside a door: outwards and
     * up. One up keeps them above obstacles
     * and plants, which may grow out there.
     */
    static final int TORCH_GAP = 2,
            TORCH_RISE = 1;
    private static final int FLAGS =
            Block.UPDATE_CLIENTS |
                    Block.UPDATE_KNOWN_SHAPE;
    /*
     * Seen from the other room, top row
     * first, bottom row on the floor. Space:
     * keep the block. Middle columns: door,
     * with the two halves of the sign.
     */
    private static final String[] FRAME = {
            "#12#",
            "#  #",
            "#  #",
            "#  #"};

    private SignedDoor() {
    }

    static boolean hasSign(
            DungeonLayout layout,
            DungeonLayout.Door door) {
        return signOf(layout, door.a()) !=
                null ||
                signOf(layout, door.b()) !=
                        null;
    }

    /**
     * Null: normal rooms and the start.
     */
    private static @Nullable RegistryObject<Block> signOf(
            DungeonLayout layout, int room) {
        return ModBlocksRegistry.LINTELS.get(
                layout.roleOf(
                        layout.rooms()
                                .get(room)));
    }

    /**
     * After the door is cut.
     */
    static void decorate(ServerLevel level,
                         DungeonLayout layout,
                         DungeonLayout.Door door,
                         BlockPos origin) {
        int first = layout.roomAt(door.cx(),
                door.cz()).id();
        Direction out = door.east() ?
                Direction.EAST :
                Direction.SOUTH;
        BlockPos base = DungeonBuilder.doorBase(
                door, origin);
        frame(level, base, out,
                DungeonBuilder.WALL_B,
                signOf(layout, first));
        frame(level, base, out.getOpposite(),
                DungeonBuilder.WALL_A,
                signOf(layout,
                        door.oppositeRoom(
                                first)));
    }

    /**
     * The same frame without a sign, on the
     * wall in front of the exit.
     */
    static void plainFrame(ServerLevel level,
                           BlockPos base,
                           Direction out,
                           int wall) {
        frame(level, base, out, wall,
                ModBlocksRegistry.DRESSED_STONE);
    }

    /**
     * On one wall, for a viewer that out
     * points to.
     */
    private static void frame(
            ServerLevel level, BlockPos base,
            Direction out, int wall,
            @Nullable RegistryObject<Block> sign) {
        if (sign == null) return;
        boolean east = out.getAxis() ==
                Direction.Axis.X;
        int left = DungeonBuilder.DOOR_LO - 1;
        BlockPos corner = base.offset(
                east ? wall : left,
                FRAME.length,
                east ? left : wall);
        Direction along = east ?
                Direction.SOUTH :
                Direction.EAST;
        for (int y = 0; y < FRAME.length; y++)
            for (int i = 0;
                 i < FRAME[y].length(); i++)
                if (FRAME[y].charAt(i) != ' ')
                    level.setBlock(
                            corner.relative(
                                    along,
                                    i).below(y),
                            block(FRAME[y].charAt(
                                            i),
                                    out, along,
                                    sign.get()),
                            FLAGS);
    }

    private static BlockState block(char c,
                                    Direction out,
                                    Direction along,
                                    Block sign) {
        if (c == '#' ||
                !(sign instanceof SignLintelBlock))
            return ModBlocksRegistry.DRESSED_STONE
                    .get().defaultBlockState();
        // '1' comes first along the wall; the
        // viewer may look from the other end.
        boolean onLeft = c == '1' ==
                (along ==
                        out.getCounterClockWise());
        return sign.defaultBlockState()
                .setValue(
                        SignLintelBlock.FACING,
                        out)
                .setValue(SignLintelBlock.SIDE,
                        onLeft ?
                                DoorHingeSide.LEFT :
                                DoorHingeSide.RIGHT);
    }
}
