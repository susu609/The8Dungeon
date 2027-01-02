package net.susu609.the8dungeon.world.level.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.NotNull;

/**
 * Dressed stone with one half of a carved
 * sign, the map icon of a room: two of them
 * side by side make the lintel over a door
 * that is two blocks wide.
 */
public class SignLintelBlock
        extends HorizontalDirectionalBlock {
    /**
     * The half, as the viewer sees it.
     */
    public static final EnumProperty<DoorHingeSide>
            SIDE =
            BlockStateProperties.DOOR_HINGE;

    public SignLintelBlock(
            Properties properties) {
        super(properties);
        registerDefaultState(
                defaultBlockState()
                        .setValue(FACING,
                                Direction.NORTH)
                        .setValue(SIDE,
                                DoorHingeSide.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block,
                    BlockState> builder) {
        builder.add(FACING, SIDE);
    }

    /**
     * Next to a left half comes the right one.
     */
    @Override
    public BlockState getStateForPlacement(
            @NotNull BlockPlaceContext context) {
        Direction facing = context
                .getHorizontalDirection()
                .getOpposite();
        BlockState left = defaultBlockState()
                .setValue(FACING, facing);
        BlockState beside = context.getLevel()
                .getBlockState(
                        context.getClickedPos()
                                .relative(
                                        facing.getClockWise()));
        return beside == left ?
                left.setValue(SIDE,
                        DoorHingeSide.RIGHT) :
                left;
    }
}
