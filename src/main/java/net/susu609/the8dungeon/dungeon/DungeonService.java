package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.WorldRandom;

public final class DungeonService {
    private static long cachedSeed;
    private static int cachedFloor;
    private static DungeonLayout cached;

    private DungeonService() {
    }

    /**
     * Sinh layout, dựng block, lưu seed, đặt điểm hồi sinh. Trả về layout để nơi gọi dùng tiếp (dịch người chơi, gửi seed...).
     * Mọi đường dựng dungeon (tự động khi mở world, lệnh /dungeon build) đều đi qua đây nên luôn nhất quán.
     */
    public static DungeonLayout build(ServerLevel level, long seed) {
        return build(level, seed, 1);
    }

    /** Build a specified floor after its caller has prepared the world for construction. */
    public static DungeonLayout build(ServerLevel level, long seed, int floor) {
        DungeonParams params = DungeonParams.forFloor(floor);
        WorldRandom world = DungeonLayout.floorRandom(seed, floor);
        DungeonLayout layout = DungeonLayout.generate(world, params);
        DungeonBuilder.build(level, layout, DungeonBuilder.fixedOrigin(params), world);
        DungeonSavedData data = DungeonSavedData.get(level);
        data.set(seed, floor);
        data.startClock(level.getGameTime());
        data.setState(layout.start().id(), RoomState.CLEARED);   // phòng vào: coi như đã khám phá
        level.setDefaultSpawnPos(BlockPos.containing(startPos(layout)), 0F);   // chết thì hồi sinh trong phòng vào
        cached = layout;
        cachedSeed = seed;
        cachedFloor = floor;
        return layout;
    }

    public static DungeonLayout layout(long seed) {
        return layout(seed, 1);
    }

    public static DungeonLayout layout(long seed, int floor) {
        if (cached == null || cachedSeed != seed || cachedFloor != floor) {
            cached = DungeonLayout.generate(seed, floor);
            cachedSeed = seed;
            cachedFloor = floor;
        }
        return cached;
    }

    /**
     * Toạ độ giữa phòng vào, đứng trên sàn.
     */
    public static Vec3 startPos(DungeonLayout layout) {
        BlockPos origin = DungeonBuilder.fixedOrigin(layout.params());
        return DungeonBuilder.roomCenter(origin, layout.start());
    }
}
