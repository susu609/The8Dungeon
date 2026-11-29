package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.WorldRandom;

public final class DungeonService {
    private static long cachedSeed;
    private static DungeonLayout cached;

    private DungeonService() {
    }

    /**
     * Sinh layout, dựng block, lưu seed, đặt điểm hồi sinh. Trả về layout để nơi gọi dùng tiếp (dịch người chơi, gửi seed...).
     * Mọi đường dựng dungeon (tự động khi mở world, lệnh /dungeon build) đều đi qua đây nên luôn nhất quán.
     */
    public static DungeonLayout build(ServerLevel level, long seed) {
        DungeonParams params = DungeonParams.current();
        WorldRandom world = new WorldRandom(seed);
        DungeonLayout layout = DungeonLayout.generate(world, params);
        DungeonBuilder.build(level, layout, DungeonBuilder.fixedOrigin(params), world);
        DungeonSavedData data = DungeonSavedData.get(level);
        data.set(seed);
        data.setState(layout.start().id(), RoomState.CLEARED);   // phòng vào: coi như đã khám phá
        level.setDefaultSpawnPos(BlockPos.containing(startPos(layout)), 0F);   // chết thì hồi sinh trong phòng vào
        return layout;
    }

    public static DungeonLayout layout(long seed) {
        if (cached == null || cachedSeed != seed) {
            cached = DungeonLayout.generate(new WorldRandom(seed), DungeonParams.current());
            cachedSeed = seed;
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
