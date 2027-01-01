package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundDungeonSeedPacket;
import net.susu609.the8dungeon.network.ClientboundRunOverPacket;
import net.susu609.the8dungeon.network.ClientboundVisitedRoomsPacket;

/**
 * Đồng bộ dungeon xuống client: seed (để client tự dựng layout) và danh sách phòng đã biết.
 * Lần đầu vào world thì đưa người chơi vào phòng vào.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class DungeonSync {

    private DungeonSync() {
    }

    /**
     * Gửi seed để client tự dựng layout. target: PLAYER (người vừa vào) hoặc ALL (vừa dựng lại dungeon).
     */
    public static void sendSeed(PacketDistributor.PacketTarget target, DungeonSavedData data) {
        Susu609Mod.PACKET_HANDLER.send(target, new ClientboundDungeonSeedPacket(true, data.seed(), data.floor()));
    }

    /** Gửi danh sách phòng đã biết cho MỌI người (dữ liệu chung của cả nhóm). */
    public static void sendRooms(DungeonSavedData data) {
        Susu609Mod.PACKET_HANDLER.send(PacketDistributor.ALL.noArg(),
                new ClientboundVisitedRoomsPacket(data.seed(), data.floor(), data.knownRooms()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DungeonView view = DungeonView.of(player.serverLevel());
        if (view == null) {
            sendSnapshot(player);
            warnOutdated(player);
            return;
        }
        view.data().setState(view.layout().start().id(), RoomState.CLEARED);   // idempotent, đặt lại nhiều lần cũng được
        CompoundTag tag = player.getPersistentData();
        if (!tag.getBoolean("entered_dungeon")) {
            BlockPos s = player.serverLevel().getSharedSpawnPos();
            player.teleportTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
            tag.putBoolean("entered_dungeon", true);
        }
        sendSnapshot(player);
    }

    /** The world is kept as it is; only the dungeon rules stay off. */
    private static void warnOutdated(ServerPlayer player) {
        if (DungeonSavedData.get(player.serverLevel()).outdated())
            player.sendSystemMessage(Component.translatable("message.susu609.dungeon.outdated"));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sendSnapshot(player);
    }

    public static void sendSnapshot(ServerPlayer player) {
        DungeonView view = DungeonView.of(player.serverLevel());
        PacketDistributor.PacketTarget me = PacketDistributor.PLAYER.with(() -> player);
        if (view == null) {
            Susu609Mod.PACKET_HANDLER.send(me, new ClientboundDungeonSeedPacket(false, 0L, 0));
            return;
        }
        // The seed resets the old snapshot before the visited rooms arrive.
        sendSeed(me, view.data());
        Susu609Mod.PACKET_HANDLER.send(me, new ClientboundVisitedRoomsPacket(view.data().seed(), view.data().floor(), view.data().knownRooms()));
        // Quitting on the run over screen must not bring the run back.
        sendRunOver(player);
    }

    /** Opens the run over screen; does nothing while the run is still going. */
    public static void sendRunOver(ServerPlayer player) {
        DungeonView view = DungeonView.of(player.server.overworld());
        // Creative players are not part of the run and keep control of the world.
        if (view == null || !view.data().runOver() || player.isCreative()) return;
        Susu609Mod.PACKET_HANDLER.send(
                PacketDistributor.PLAYER.with(
                        () -> player),
                ClientboundRunOverPacket.of(
                        view, player));
    }
}
