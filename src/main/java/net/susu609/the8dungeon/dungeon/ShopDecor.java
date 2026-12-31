package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.susu609.the8dungeon.dungeon.DungeonShop.Anchor;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.world.WorldRandom;

/**
 * Blocks of the shop room: floor, counter, weapon rack, stands and the clutter of someone living there.
 * Coordinates and directions are canonical (entrance south); {@link Anchor} turns them.
 */
final class ShopDecor {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int LAST = DungeonShop.SIZE - 1;

    /** z of both ends of the weapon rack on the west wall; a lantern stands at each end. */
    private static final int RACK_FROM = 1, RACK_TO = 9;

    private static final int WORN_PATCHES = 9;
    private static final int WORN_HEIGHT = 7;
    private static final double MOSSY = 0.6;

    private static final BlockState FLOOR = Blocks.DARK_OAK_PLANKS.defaultBlockState();
    private static final BlockState LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState SLAB = Blocks.SPRUCE_SLAB.defaultBlockState();
    private static final BlockState STAIRS =
            Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState BOOKSHELF = Blocks.BOOKSHELF.defaultBlockState();
    private static final BlockState COBWEB = Blocks.COBWEB.defaultBlockState();

    private final ServerLevel level;
    private final Anchor anchor;
    private final Rotation rotation;

    private ShopDecor(ServerLevel level, Anchor anchor) {
        this.level = level;
        this.anchor = anchor;
        this.rotation = DungeonShop.rotation(anchor.side());
    }

    /** The random part only wears the walls, so every shop keeps the same readable shape. */
    static void place(ServerLevel level, Anchor anchor, WorldRandom random) {
        ShopDecor decor = new ShopDecor(level, anchor);
        decor.floor();
        decor.counter();
        decor.counterLights();
        decor.weaponRack();
        decor.itemStands();
        decor.priceBoards();
        decor.backWall();
        decor.wallShelf();
        decor.clutter();
        decor.wornWalls(random);
    }

    private void set(int x, int y, int z, BlockState state) {
        level.setBlock(anchor.at(x, y, z), state.rotate(rotation), FLAGS);
    }

    private void floor() {
        for (int x = 1; x < LAST; x++)
            for (int z = 1; z < LAST; z++)
                set(x, 0, z, FLOOR);
    }

    /** Also the step that lifts the merchant above the counter. */
    private void counter() {
        for (char symbol : new char[]{'C', Kind.RELIC.symbol})
            for (int[] c : DungeonShop.cellsOf(symbol)) {
                set(c[0], 1, c[1], STAIRS.setValue(StairBlock.FACING, Direction.NORTH));
                set(c[0], 1, c[1] - 1, SLAB);
            }
        for (int[] c : DungeonShop.cellsOf('R')) {
            set(c[0], 1, c[1], Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            // Invisible light above the rune.
            set(c[0], 3, c[1], Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12));
        }
    }

    /** Beam on two posts over the counter, lanterns hanging on both sides of the merchant. */
    private void counterLights() {
        for (int y = 1; y <= 4; y++) {
            set(4, y, 3, LOG);
            set(11, y, 3, LOG);
        }
        for (int x = 4; x <= 11; x++)
            set(x, 5, 3, LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        set(6, 4, 3, LANTERN.setValue(LanternBlock.HANGING, true));
        set(9, 4, 3, LANTERN.setValue(LanternBlock.HANGING, true));
    }

    /** Cabinet below, board to hang weapons on, beam above. Lanterns at both ends and in the middle. */
    private void weaponRack() {
        int x = DungeonShop.cellsOf('W').get(0)[0];
        BlockState board = Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.EAST)
                .setValue(TrapDoorBlock.OPEN, true);
        for (int z = RACK_FROM; z <= RACK_TO; z++) {
            set(x, 1, z, LOG);
            set(x, 2, z, board);
            set(x, 3, z, SLAB);
        }
        for (int[] c : DungeonShop.cellsOf('W'))
            set(x, 1, c[1], FLOOR);
        for (int z : new int[]{RACK_FROM, (RACK_FROM + RACK_TO) / 2, RACK_TO})
            set(x, 2, z, LANTERN);
    }

    private void itemStands() {
        for (int[] c : DungeonShop.cellsOf('I'))
            set(c[0], 1, c[1], c[0] == 11 ? barrel(Direction.UP) : STAIRS.setValue(StairBlock.FACING, Direction.WEST));
        for (int z : new int[]{RACK_FROM, RACK_TO}) {
            set(14, 1, z, FENCE);
            set(14, 2, z, LANTERN);
        }
    }

    /** An empty sign per offer; the price on it is drawn by the offer's text display. */
    private void priceBoards() {
        for (Kind kind : Kind.values()) {
            Direction front = DungeonShop.boardSide(kind);
            for (int[] c : DungeonShop.cellsOf(kind.symbol)) {
                int x = c[0] + front.getStepX(), z = c[1] + front.getStepZ();
                set(x, 1, z, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front));
                // Waxed: players cannot write on it.
                if (level.getBlockEntity(anchor.at(x, 1, z)) instanceof SignBlockEntity sign) sign.setWaxed(true);
            }
        }
    }

    /** Low behind the merchant, stacked at the sides: nothing competes with the merchant's outline. */
    private void backWall() {
        for (int x = 4; x <= 11; x++)
            set(x, 1, 1, x % 2 == 0 ? barrel(Direction.UP) : BOOKSHELF);
        set(3, 1, 1, barrel(Direction.SOUTH));
        set(3, 2, 1, barrel(Direction.UP));
        set(4, 2, 1, BOOKSHELF);
        set(5, 2, 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3));
        set(11, 2, 1, barrel(Direction.SOUTH));
        set(12, 1, 1, barrel(Direction.SOUTH));
        set(12, 2, 1, barrel(Direction.SOUTH));
        set(12, 3, 1, barrel(Direction.UP));
        set(13, 1, 1, barrel(Direction.UP));
    }

    /** Shelf on the east wall, above the stands. */
    private void wallShelf() {
        for (int z = 4; z <= 8; z++)
            set(14, 3, z, SLAB.setValue(SlabBlock.TYPE, SlabType.TOP));
        set(14, 4, 4, barrel(Direction.WEST));
        set(14, 4, 5, Blocks.POTTED_BROWN_MUSHROOM.defaultBlockState());
        set(14, 4, 6, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2));
        set(14, 4, 7, BOOKSHELF);
        set(14, 4, 8, Blocks.FLOWER_POT.defaultBlockState());
    }

    /** Stock piled in the front corners, clear of the entrance. Cobwebs hang above head height. */
    private void clutter() {
        set(1, 1, 14, barrel(Direction.UP));
        set(1, 2, 14, barrel(Direction.EAST));
        set(2, 1, 14, barrel(Direction.NORTH));
        set(1, 1, 13, barrel(Direction.EAST));
        set(14, 1, 14, barrel(Direction.NORTH));
        set(14, 2, 14, barrel(Direction.UP));
        set(14, 1, 13, barrel(Direction.UP));
        set(14, 2, 13, Blocks.CANDLE.defaultBlockState());
        for (int[] c : new int[][]{{1, 4, 1}, {14, 4, 1}, {5, 6, 3}, {1, 4, 14}, {14, 5, 8}})
            set(c[0], c[1], c[2], COBWEB);
    }

    /** Mossy patches near the floor, cracked ones higher up. Only wall bricks change, never a doorway. */
    private void wornWalls(WorldRandom random) {
        for (int i = 0; i < WORN_PATCHES; i++) {
            int wall = random.nextInt(4);
            int along = random.nextRange(1, LAST - 1);
            boolean mossy = random.chance(MOSSY);
            int y = mossy ? random.nextRange(1, 2) : random.nextRange(2, WORN_HEIGHT);
            wornPatch(random, wall, along, y, (mossy ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS)
                    .defaultBlockState());
        }
    }

    /** A plus shape with some of its corners. */
    private void wornPatch(WorldRandom random, int wall, int along, int y, BlockState worn) {
        for (int da = -1; da <= 1; da++)
            for (int dy = -1; dy <= 1; dy++) {
                boolean corner = da != 0 && dy != 0;
                int a = along + da;
                if (corner && random.chance(0.6) || a < 1 || a >= LAST || y + dy < 1) continue;
                int x = wall == 0 ? 0 : wall == 1 ? LAST : a;
                int z = wall == 2 ? 0 : wall == 3 ? LAST : a;
                BlockPos pos = anchor.at(x, y + dy, z);
                if (level.getBlockState(pos).is(Blocks.STONE_BRICKS)) level.setBlock(pos, worn, FLAGS);
            }
    }

    private static BlockState barrel(Direction facing) {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
    }
}
