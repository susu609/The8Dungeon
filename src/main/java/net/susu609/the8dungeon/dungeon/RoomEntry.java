package net.susu609.the8dungeon.dungeon;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Mỗi tick: người chơi đang đứng trong phòng HIDDEN và đã cách tường ≥ 2 block → RoomCombat.enter.
 * Mỗi ô dungeon = 1 chunk, nên tìm phòng chỉ cần toạ độ chunk. Không cần nhớ trạng thái "sắp vào".
 * Trong lúc chưa đủ sâu, client tự đi vào (DoorAutoWalk).
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class RoomEntry {
    private static final double WALL = 2;
            // cách tường bao nhiêu block mới khoá cửa (để gate không sập lên người)

    private RoomEntry() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!DungeonView.isPlaying(player)) return;
        DungeonView view = DungeonView.of(player.serverLevel());
        if (view == null) return;

        DungeonLayout.Room room =
                view.roomAtChunk(player.getBlockX() >> 4, player.getBlockZ() >> 4);
        if (room != null)
            onInRoom(player, view, room);
    }

    /**
     * Runs every tick for the room the
     * player stands in.
     */
    private static void onInRoom(
            ServerPlayer player,
            DungeonView view,
            DungeonLayout.Room room) {
        RoomState state =
                view.data().state(room.id());
        if (state == RoomState.CLEARED &&
                view.data()
                        .hasPendingRewards()) {
            RoomRewards.retry(player, view,
                    room);   // spawn failed
            // earlier
        } else if (state == RoomState.HIDDEN &&
                isDeepInside(player, view,
                        room)) {
            RoomCombat.enter(player, view,
                    room);
        }
    }

    private static boolean isDeepInside(
            ServerPlayer player,
            DungeonView view,
            DungeonLayout.Room room) {
        AABB core = DungeonBuilder.roomBox(view.origin(), room).deflate(WALL, 0, WALL);
        return core.contains(player.position());
    }
}
