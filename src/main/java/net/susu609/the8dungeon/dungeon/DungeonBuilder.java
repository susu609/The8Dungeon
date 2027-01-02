package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Door;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.init.ModBlocksRegistry;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;
import net.susu609.the8dungeon.world.level.block.entity.PropEntity;
import net.susu609.the8dungeon.world.torch.TorchBurn;

import java.util.ArrayList;
import java.util.List;

/**
 * Biến DungeonLayout (dữ liệu) thành block thật trong world.
 * <p>
 * Cắt dọc một phòng (trục Y, tính từ origin.y):
 * y = 0                  sàn  : STONE
 * y = 1 .. 16            rỗng : AIR (tường ngoài rìa là STONE_BRICKS)
 * y = 17                 trần : STONE_BRICKS
 * <p>
 * Mỗi phòng có tường riêng (tường dày 1). Hai phòng kề nhau có 2 lớp tường liền nhau,
 * cửa là lỗ khoét xuyên qua cả hai lớp: rộng 2 block (vị trí 7 và 8 của ô lưới), cao DOOR_HEIGHT.
 */
public final class DungeonBuilder {

    // Cao độ mặt sàn cố định của mọi dungeon.
    public static final int FLOOR_Y = 0;
    private static final int CELL = RoomPreset.CELL;
    private static final int HEIGHT = RoomPreset.INTERIOR_HEIGHT;
    private static final int DOOR_HEIGHT = 3;
    static final int WALL_A = 15, WALL_B = 16;
            // hai lớp tường của cửa
    static final int DOOR_LO = 7, DOOR_HI = 8;
            // hai block của lỗ cửa
    private static final double PLAYER_HALF =
            0.3;
            // half of the player's hitbox width
    private static final int TORCH_SIDE_LO = 6, TORCH_SIDE_HI = 9;   // hai bên mép cửa
    private static final int TORCH_IN_A = 14, TORCH_IN_B = 17;       // sát mặt trong tường A và B
    private static final double LIT_CHANCE = 0.75;
    private static final double WEAK_SHARE = 0.5;   // tạm: trong 25% còn lại, nửa yếu, nửa tắt; bạn chốt số thật
    // 2 = gửi thay đổi cho client, 16 = bỏ qua cập nhật hình dạng block lân cận (nhanh hơn khi đặt hàng loạt).
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private DungeonBuilder() {
    }

    private static int tierOf(DungeonLayout layout, Room room) {
        int max = 1;
        for (Room r : layout.rooms()) max = Math.max(max, layout.distanceFromStart(r));
        return Math.min(2, (layout.distanceFromStart(room) - 1) * 3 / max);
    }

    // ---------- Toạ độ dùng chung (một công thức duy nhất, server và client cùng gọi) ----------

    /**
     * Góc (x, z nhỏ nhất) của ô lưới đầu tiên của phòng, y = sàn.
     */
    public static BlockPos roomCorner(BlockPos origin, Room room) {
        return new BlockPos(origin.getX() + room.cx() * CELL, origin.getY(), origin.getZ() + room.cz() * CELL);
    }

    /**
     * Giữa phòng, đứng trên sàn (y = sàn + 1).
     */
    public static Vec3 roomCenter(BlockPos origin, Room room) {
        return new Vec3(origin.getX() + (room.cx() + room.cellsX() / 2.0) * CELL,
                origin.getY() + 1,
                origin.getZ() + (room.cz() + room.cellsZ() / 2.0) * CELL);
    }

    /**
     * Góc của ô lưới chứa cửa; mọi toạ độ của cửa (lỗ, đuốc, gate) đều tính từ đây.
     */
    public static BlockPos doorBase(Door door, BlockPos origin) {
        return new BlockPos(origin.getX() + door.cx() * CELL, origin.getY(), origin.getZ() + door.cz() * CELL);
    }

    /**
     * Tâm lỗ cửa, đứng trên sàn: chính là vị trí đặt gate. Cửa đông: giữa hai lớp tường theo x; cửa nam: theo z.
     */
    public static Vec3 doorCenter(Door door, BlockPos origin) {
        BlockPos base = doorBase(door, origin);
        double y = origin.getY() + 1;
        return door.east()
                ? new Vec3(base.getX() + WALL_B, y, base.getZ() + DOOR_HI)
                : new Vec3(base.getX() + DOOR_HI, y, base.getZ() + WALL_B);
    }

    /** Walking samples must be within the door height and near each other. */
    public static int doorWalkCrossing(Door door, BlockPos origin, Vec3 from, Vec3 to) {
        double y = doorCenter(door, origin).y;
        if (from.distanceToSqr(to) > 4.0
                || from.y < y - 0.01 || to.y < y - 0.01
                || from.y > y + DOOR_HEIGHT - 1.0
                || to.y > y + DOOR_HEIGHT - 1.0) return 0;
        return doorCrossing(door, origin, from.x, from.z, to.x, to.z);
    }

    /**
     * Door threshold crossing, used by the
     * client AutoWalk. The threshold is the
     * plane between the two
     * wall layers (doorCenter). Returns +1 /
     * -1 (direction along the door axis,
     * toward +x/+z or -x/-z)
     * when the move from (x0,z0) to (x1,z1)
     * crosses that plane while the player's
     * whole body stays inside
     * the opening, and the move is mostly
     * along the axis. Returns 0 otherwise:
     * standing still, walking
     * along the wall, brushing the door
     * edge, or never reaching the threshold.
     */
    public static int doorCrossing(Door door,
                                   BlockPos origin,
                                   double x0,
                                   double z0,
                                   double x1,
                                   double z1) {
        Vec3 c = doorCenter(door, origin);
        double a0 = door.east() ? x0 - c.x :
                z0 -
                        c.z;        // along
        // the door axis, 0 = threshold
        double a1 = door.east() ? x1 - c.x :
                z1 - c.z;
        double s0 = door.east() ? z0 - c.z :
                x0 -
                        c.x;        // across
        // the opening, 0 = middle
        double s1 = door.east() ? z1 - c.z :
                x1 - c.x;
        if (a0 * a1 > 0 || a0 == a1)
            return 0;                 // did
        // not cross the plane
        double free =
                (DOOR_HI - DOOR_LO + 1) / 2.0 -
                        PLAYER_HALF; // body
        // must not touch the jambs
        if (Math.abs(s0) > free ||
                Math.abs(s1) > free) return 0;
        if (Math.abs(a1 - a0) <=
                Math.abs(s1 - s0))
            return 0;  // mostly sideways
        return a1 > a0 ? 1 : -1;
    }

    /**
     * Tâm các cửa của phòng, toạ độ LOCAL trong phòng (block tính từ góc phòng), để quái né cửa.
     */
    static List<int[]> doorPoints(DungeonLayout layout, Room room, BlockPos origin) {
        BlockPos corner = roomCorner(origin, room);
        List<int[]> out = new ArrayList<>();
        for (Door d : layout.doors()) {
            if (d.a() != room.id() && d.b() != room.id()) continue;     // cửa của phòng khác
            Vec3 c = doorCenter(d, origin);
            out.add(new int[]{(int) (c.x - corner.getX()), (int) (c.z - corner.getZ())});
        }
        return out;
    }

    /**
     * Góc cố định của lưới: ô giữa (nơi đặt phòng vào) trùng chunk (0, 0), sàn ở y = FLOOR_Y.
     * Lưới 13x13: ô giữa là 6, nên góc là (-96, 0, -96) và phòng vào phủ block x, z từ 0 đến 15.
     */
    public static BlockPos fixedOrigin(DungeonParams params) {
        return new BlockPos(-(params.gridW() / 2) * CELL, FLOOR_Y, -(params.gridD() / 2) * CELL);
    }

    // Chiều cao cần thiết tính từ origin.y (sàn + rỗng + trần).
    public static int totalHeight() {
        return HEIGHT + 2;
    }

    public static AABB roomBox(BlockPos origin, Room room) {
        BlockPos c = roomCorner(origin, room);
        return new AABB(c.getX(), c.getY(), c.getZ(),
                c.getX() + room.cellsX() * CELL, c.getY() + totalHeight(), c.getZ() + room.cellsZ() * CELL);
    }

    /**
     * Lên kế hoạch quái của phòng: bốc 1 pool theo (vai trò, độ sâu), rồi chọn vị trí cho từng con.
     * Vai trò không có pool (SHOP, TREASURE, START...) trả danh sách rỗng, tức là phòng không có quái.
     */
    public static List<MobSpot> planMobs(
            WorldRandom world, Room room,
            Role role, int tier,
            List<int[]> doors,
            boolean[][] obstacles) {
        WorldRandom r = world.fork("mobs").at(room.cx(), room.cz());   // mỗi phòng 1 dãy riêng
        List<MobPool> options = MobPool.of(role, tier);
        if (options.isEmpty()) return List.of();
        MobPool pool = options.get(r.nextInt(options.size()));          // bốc 1 kiểu đội hình
        List<MobSpot> out = new ArrayList<>();
        for (RoomMob m : pool.mobs) {
            if (role != Role.NORMAL && out.isEmpty()) {                 // elite / boss: con đầu đứng giữa phòng
                out.add(new MobSpot(m, room.cellsX() * CELL / 2, room.cellsZ() * CELL / 2));
                continue;
            }
            int[] c = pickSpot(r, room, doors,
                    obstacles);
            out.add(new MobSpot(m, c[0], c[1]));
        }
        return out;
    }

    /**
     * Random cell at least 3 blocks from the
     * walls, away from doors and obstacles.
     */
    private static int[] pickSpot(
            WorldRandom r, Room room,
            List<int[]> doors,
            boolean[][] obstacles) {
        int lx, lz, tries = 0;
        do {
            lx = r.nextRange(3,
                    room.cellsX() * CELL - 4);
            lz = r.nextRange(3,
                    room.cellsZ() * CELL - 4);
        } while ((nearDoor(lx, lz, doors) ||
                RoomObstacles.blocked(
                        obstacles, lx, lz)) &&
                ++tries < 10);
        // Never stand inside an obstacle: after
        // 10 tries take the first free cell in
        // scan order.
        for (int i = 0; RoomObstacles.blocked(
                obstacles, lx, lz); i++) {
            lx = 3 + i % 10;
            lz = 3 + i / 10;
        }
        return new int[]{lx, lz};
    }

    private static void decorateRoom(
            ServerLevel level,
            DungeonLayout layout, Room room,
            BlockPos origin,
            WorldRandom world) {
        switch (layout.roleOf(room)) {
            case TREASURE ->
                    placeTreasure(level, room,
                            origin, world);
            case SHOP ->
                    DungeonShop.build(level, layout,
                            room, origin, world);
            case MYSTERY ->
                    DungeonEvents.spawn(
                            level,
                            room,
                            origin,
                            world
                    );
            case BOSS -> placeBossTorches(level,
                    room,
                    origin, world);
            default -> {
            }                                    // các loại khác: làm sau
        }
    }

    private static void placeTreasure(
            ServerLevel level, Room room,
            BlockPos origin,
            WorldRandom world) {
        PedestalEntity p = ModEntitiesRegistry.PEDESTAL.get().create(level);
        if (p == null) return;
        Vec3 c = roomCenter(origin, room);
        p.setPos(c.x, c.y, c.z);
        level.addFreshEntity(p);
        // Rune ngẫu nhiên theo seed; bệ giữ
        // id, ItemDisplay chỉ để nhìn.
        List<RuneDefinition> runes =
                List.copyOf(RuneRegistry.all());
        if (!runes.isEmpty())
            p.placeRune(level, runes.get(
                            world.fork("rune")
                                    .at(room.cx(),
                                            room.cz())
                                    .nextInt(
                                            runes.size()))
                    .id());
    }

    private static boolean nearDoor(int lx, int lz, List<int[]> doors) {
        for (int[] d : doors) {
            int dx = lx - d[0], dz = lz - d[1];
            if (dx * dx + dz * dz < 6 * 6) return true;      // so bình phương, khỏi phải tính căn
        }
        return false;
    }

    /**
     * @param origin góc (x, y, z) của ô lưới (0, 0); x và z nên chia hết cho 16 để mỗi phòng khớp đúng 1 chunk.
     *               y là cao độ của mặt sàn.
     * @param world  nguồn ngẫu nhiên theo seed (đuốc roll theo toạ độ).
     */
    public static void build(ServerLevel level, DungeonLayout layout, BlockPos origin, WorldRandom world) {
        if (origin.getY() < level.getMinBuildHeight() || origin.getY() + totalHeight() > level.getMaxBuildHeight()) {
            throw new IllegalArgumentException("Dungeon vượt quá giới hạn chiều cao của world.");
        }
        clearOld(level, layout, origin);
        for (Room room : layout.rooms())
            buildShell(level, room, origin);

        // Khoét cửa sau khi mọi phòng đã
        // dựng xong, nếu không tường của
        // phòng dựng sau sẽ lấp lại lỗ.
        for (Door door : layout.doors()) {
            carveDoor(level, door, origin);
        }
        // Đuốc đặt SAU khi khoét: block
        // tường cạnh lỗ (local 6 và 9) vẫn
        // là gạch nên đuốc có chỗ bám.
        for (Door door : layout.doors()) {
            boolean sign =
                    SignedDoor.hasSign(layout,
                            door);
            placeDoorTorches(level, world, door,
                    origin, sign ?
                            SignedDoor.TORCH_GAP :
                            0,
                    sign ?
                            SignedDoor.TORCH_RISE :
                            0);
            if (sign)
                SignedDoor.decorate(level,
                        layout,
                        door, origin);
        }
        for (Door door : layout.doors()) {
            placeDoorGate(level, door, origin);
        }
        for (Room room : layout.rooms()) {
            fillRoom(level, layout, room,
                    origin, world);
            decorateRoom(level, layout, room,
                    origin, world);
        }
    }

    /**
     * Rebuild: blocks get overwritten, entities
     * do not, so remove the old ones (gates,
     * pedestals, room mobs, shop).
     */
    private static void clearOld(
            ServerLevel level,
            DungeonLayout layout,
            BlockPos origin) {
        AABB area = new AABB(origin.getX(),
                origin.getY(), origin.getZ(),
                origin.getX() + layout.params()
                        .gridW() * CELL,
                origin.getY() + totalHeight(),
                origin.getZ() + layout.params()
                        .gridD() * CELL);
        level.getEntitiesOfClass(
                        PropEntity.class, area)
                .forEach(Entity::discard);
        level.getEntitiesOfClass(Mob.class,
                        area,
                        RoomTag::isRoomMob)
                .forEach(Entity::discard);
        level.getEntitiesOfClass(Entity.class,
                        area,
                        e -> e.getTags().contains(
                                PedestalEntity.DISPLAY_TAG))
                .forEach(Entity::discard);
        // Shop: merchant + offer visuals, and
        // the old offers (new dungeon = new
        // merchandise).
        DungeonShop.clear(level, area);
        BossRewardData.get(level).clear();
    }

    /**
     * Floor, walls and ceiling of one room.
     */
    private static void buildShell(
            ServerLevel level, Room room,
            BlockPos origin) {
        BlockState stone =
                Blocks.STONE.defaultBlockState();
        BlockState bricks =
                Blocks.STONE_BRICKS.defaultBlockState();
        BlockState air =
                Blocks.AIR.defaultBlockState();
        BlockPos corner =
                roomCorner(origin, room);
        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();
        int sizeX = room.cellsX() * CELL;
        int sizeZ = room.cellsZ() * CELL;
        for (int dx = 0; dx < sizeX; dx++)
            for (int dz = 0; dz < sizeZ; dz++) {
                boolean wall =
                        dx == 0 || dz == 0
                                ||
                                dx == sizeX - 1
                                ||
                                dz == sizeZ - 1;
                level.setBlock(
                        pos.setWithOffset(
                                corner,
                                dx, 0, dz),
                        stone, FLAGS);
                for (int dy = 1; dy <= HEIGHT;
                     dy++)
                    level.setBlock(
                            pos.setWithOffset(
                                    corner,
                                    dx, dy, dz),
                            wall ? bricks : air,
                            FLAGS);
                level.setBlock(
                        pos.setWithOffset(
                                corner,
                                dx, HEIGHT + 1,
                                dz),
                        bricks, FLAGS);
            }
    }

    /**
     * Order: obstacles -> pots -> chest -> mobs
     * -> vegetation. Each step marks or reads
     * the same mask, so nothing overlaps.
     */
    private static void fillRoom(
            ServerLevel level,
            DungeonLayout layout, Room room,
            BlockPos origin,
            WorldRandom world) {
        Role role = layout.roleOf(room);
        // Only normal rooms scale with depth.
        int tier = role == Role.NORMAL
                ? tierOf(layout, room) : 0;
        BlockPos corner = roomCorner(origin, room);
        List<int[]> doors =
                doorPoints(layout, room,
                        origin);
        // null except in NORMAL 1x1 rooms.
        boolean[][] obstacles =
                RoomObstacles.plan(world, room,
                        role, tier);
        if (obstacles != null) {
            placeObstacles(level, corner,
                    obstacles);
            placePots(level, room, corner,
                    obstacles, world);
            placeNaturalChest(level, room,
                    corner,
                    obstacles, doors, world);
        }
        List<MobSpot> spots = planMobs(world,
                room, role, tier, doors,
                obstacles);
        if (role != Role.SHOP
                && role != Role.MYSTERY)
            placeVegetation(level, room, corner,
                    obstacles, spots, world);
        for (MobSpot s : spots)
            spawnMob(level, room, corner, s);
    }

    /**
     * pots() also marks its cells in the mask,
     * so later steps avoid them.
     */
    private static void placePots(
            ServerLevel level, Room room,
            BlockPos corner,
            boolean[][] obstacles,
            WorldRandom world) {
        BlockState pot = Blocks.DECORATED_POT
                .defaultBlockState();
        for (int[] c : RoomObstacles.pots(
                world.fork("pots")
                        .at(room.cx(),
                                room.cz()),
                obstacles))
            level.setBlock(corner.offset(
                            c[0], 1, c[1]),
                    pot, FLAGS);
    }

    /**
     * planNatural() marks the chest cell in the
     * mask too.
     */
    private static void placeNaturalChest(
            ServerLevel level, Room room,
            BlockPos corner,
            boolean[][] obstacles,
            List<int[]> doors,
            WorldRandom world) {
        int[] c =
                ChestRewards.planNatural(world,
                        room, obstacles, doors);
        if (c == null) return;
        ChestRewards.spawn(level,
                corner.getX() + c[0] + 0.5,
                corner.getY() + 1,
                corner.getZ() + c[1] + 0.5,
                ChestRewards.facingCenter(
                        c[0], c[1],
                        RoomObstacles.SIZE,
                        RoomObstacles.SIZE),
                ChestRewards.seedFor(world,
                        "natural", room.id(),
                        0),
                ChestEntity.Variant.NATURAL);
    }

    /**
     * Frozen and invulnerable until the room's
     * combat starts.
     */
    private static void spawnMob(
            ServerLevel level, Room room,
            BlockPos corner, MobSpot s) {
        Mob mob = s.mob().type.get()
                .create(level);
        if (mob == null) return;
        s.mob().equip(mob);
        mob.moveTo(corner.getX() + s.lx() + 0.5,
                corner.getY() + 1,
                corner.getZ() + s.lz() + 0.5,
                0F, 0F);
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        // Stays when players are far away.
        mob.setPersistenceRequired();
        mob.addTag(RoomTag.of(room));
        level.addFreshEntity(mob);
    }

    /**
     * Decorative plants (1x1 rooms only).
     * Placed with FLAGS (no neighbour
     * updates); they stay on the
     * stone floor thanks to mixins
     * ModBushBlock / ModMushroomBlock.
     * Placed once at build: never regrow.
     */
    private static void placeVegetation(
            ServerLevel level, Room room,
            BlockPos corner,
            boolean[][] obstacles,
            List<MobSpot> spots,
            WorldRandom world) {
        if (room.cellsX() != 1 ||
                room.cellsZ() != 1) return;
        boolean[][] mask =
                obstacles != null ? obstacles
                        :
                        new boolean[RoomObstacles.SIZE][RoomObstacles.SIZE];
        List<int[]> reserved =
                new ArrayList<>();
        for (MobSpot s : spots)
            reserved.add(
                    new int[]{s.lx(), s.lz()});
        BlockState[] kinds = {
                Blocks.GRASS.defaultBlockState(),
                // "short grass" in 1.20.1
                Blocks.TALL_GRASS.defaultBlockState(),
                Blocks.BROWN_MUSHROOM.defaultBlockState(),
                Blocks.RED_MUSHROOM.defaultBlockState()};
        for (int[] p : RoomObstacles.vegetation(
                world.fork("plants")
                        .at(room.cx(),
                                room.cz()),
                mask, reserved)) {
            BlockPos pos =
                    corner.offset(p[0], 1,
                            p[1]);
            BlockState state = kinds[p[2]];
            if (p[2] ==
                    RoomObstacles.TALL_GRASS) {
                level.setBlock(pos,
                        state.setValue(
                                DoublePlantBlock.HALF,
                                DoubleBlockHalf.LOWER),
                        FLAGS);
                level.setBlock(pos.above(),
                        state.setValue(
                                DoublePlantBlock.HALF,
                                DoubleBlockHalf.UPPER),
                        FLAGS);
            } else {
                level.setBlock(pos, state,
                        FLAGS);
            }
        }
    }

    /**
     * Obstacle column: COBBLESTONE at y+1,
     * bottom COBBLESTONE_SLAB at y+2 (1.5
     * blocks: too high for a normal jump).
     * Blocks are already unbreakable
     * (OnPlayerEventBreakSpeedEvent cancels
     * every BreakEvent).
     */
    private static void placeObstacles(
            ServerLevel level, BlockPos corner,
            boolean[][] mask) {
        BlockState cobble =
                Blocks.COBBLESTONE.defaultBlockState();
        BlockState slab =
                Blocks.COBBLESTONE_SLAB.defaultBlockState();    // default = bottom half
        for (int x = 0; x < RoomObstacles.SIZE;
             x++)
            for (int z = 0;
                 z < RoomObstacles.SIZE; z++) {
                if (!mask[x][z]) continue;
                level.setBlock(
                        corner.offset(x, 1, z),
                        cobble, FLAGS);
                level.setBlock(
                        corner.offset(x, 2, z),
                        slab, FLAGS);
            }
    }

    private static void placeDoorTorches(
            ServerLevel level,
            WorldRandom world, Door door,
            BlockPos origin, int gap,
            int rise) {
        BlockPos base = doorBase(door, origin);
        int y = origin.getY() + 2 + rise;
        for (int side : new int[]{
                TORCH_SIDE_LO - gap,
                TORCH_SIDE_HI + gap}) {
            if (door.east()) {
                placeTorch(level, world, new BlockPos(base.getX() + TORCH_IN_A, y, base.getZ() + side), Direction.WEST);
                placeTorch(level, world, new BlockPos(base.getX() + TORCH_IN_B, y, base.getZ() + side), Direction.EAST);
            } else {
                placeTorch(level, world, new BlockPos(base.getX() + side, y, base.getZ() + TORCH_IN_A), Direction.NORTH);
                placeTorch(level, world, new BlockPos(base.getX() + side, y, base.getZ() + TORCH_IN_B), Direction.SOUTH);
            }
        }
    }

    /**
     * One torch in the middle of each cell of
     * both long walls: the torches at the
     * only door do not reach the far end.
     */
    private static void placeBossTorches(
            ServerLevel level, Room room,
            BlockPos origin,
            WorldRandom world) {
        boolean alongX =
                room.cellsX() > room.cellsZ();
        int cells = Math.max(room.cellsX(),
                room.cellsZ());
        Direction side = alongX ?
                Direction.SOUTH :
                Direction.EAST;
        BlockPos corner =
                roomCorner(origin, room)
                        .above(2 +
                                SignedDoor.TORCH_RISE);
        for (int i = 0; i < cells; i++) {
            int along = i * CELL + DOOR_HI;
            BlockPos near = alongX ?
                    corner.offset(along, 0, 1) :
                    corner.offset(1, 0, along);
            placeTorchOnWall(level, world, near,
                    side);
            placeTorchOnWall(level, world,
                    near.relative(side,
                            CELL - 3),
                    side.getOpposite());
        }
    }

    /**
     * Skips the cell that has the door.
     */
    private static void placeTorchOnWall(
            ServerLevel level,
            WorldRandom world,
            BlockPos pos, Direction facing) {
        if (level.getBlockState(pos.relative(
                        facing.getOpposite()))
                .is(Blocks.STONE_BRICKS))
            placeTorch(level, world, pos,
                    facing);
    }

    private static void placeTorch(ServerLevel level, WorldRandom world, BlockPos pos, Direction facing) {
        // Khóa theo (x, z) của đuốc: cùng seed ra cùng kết quả, không phụ thuộc thứ tự lặp.
        WorldRandom r = world.fork("torch").at(pos.getX(), pos.getZ());

        if (r.chance(LIT_CHANCE)) {
            level.setBlock(pos, lit(facing), FLAGS);                       // sáng, cháy LIT_TICKS
        } else if (r.chance(WEAK_SHARE)) {
            // Yếu: lên lịch WEAK_TICKS TRƯỚC rồi mới đặt đuốc. Cùng (pos, block) chỉ giữ lịch ĐẦU TIÊN,
            // nên LIT_TICKS mà mixin onPlace lên lịch sau đó bị bỏ qua. Đảo thứ tự hai dòng là hỏng.
            level.scheduleTick(pos, Blocks.WALL_TORCH, TorchBurn.WEAK_TICKS);
            level.setBlock(pos, lit(facing), FLAGS);
        } else {
            level.setBlock(pos, ModBlocksRegistry.WALL_TORCH_OFF.get().defaultBlockState().setValue(WallTorchBlock.FACING, facing), FLAGS);      // tắt
        }
    }

    private static BlockState lit(Direction facing) {
        return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
    }

    private static void carveDoor(
            ServerLevel level, Door door,
            BlockPos origin) {
        BlockPos base = doorBase(door, origin);
        BlockState air =
                Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();

        // Hai lớp tường: local 15 của ô này và local 0 của ô bên cạnh (tức WALL_A, WALL_B tính từ góc ô này).
        // Lỗ rộng 2 block: DOOR_LO..DOOR_HI. Cửa đông: tường chạy theo x, lỗ theo z; cửa nam thì ngược lại.
        for (int wall = WALL_A; wall <= WALL_B; wall++) {
            for (int side = DOOR_LO; side <= DOOR_HI; side++) {
                for (int dy = 1; dy <= DOOR_HEIGHT; dy++) {
                    int x = base.getX() + (door.east() ? wall : side);
                    int z = base.getZ() + (door.east() ? side : wall);
                    level.setBlock(pos.set(x, origin.getY() + dy, z), air, FLAGS);
                }
            }
        }
    }

    private static void placeGate(ServerLevel level, double x, double y, double z, float yaw) {
        GateEntity gate = ModEntitiesRegistry.GATE.get().create(level);
        if (gate == null) return;
        gate.setPos(x, y, z);
        gate.setYRot(yaw);
        level.addFreshEntity(gate);
    }

    private static void placeDoorGate(ServerLevel level, Door door, BlockPos origin) {
        Vec3 c = doorCenter(door, origin);
        placeGate(level, c.x, c.y, c.z, door.east() ? 90F : 0F);        // cửa đông xoay 90°, cửa nam 0°
    }

    // Kết quả: loại quái + vị trí local trong phòng
    public record MobSpot(RoomMob mob, int lx, int lz) {
    }
}
