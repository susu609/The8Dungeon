package net.susu609.the8dungeon.dungeon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.AABB;
import net.susu609.the8dungeon.rune.RuneEffects;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

import java.util.List;

/**
 * Luật trạng thái phòng: HIDDEN → (COMBAT) → CLEARED.
 * Không tự nghe event; RoomEntry và RoomClear gọi vào đây.
 */
public final class RoomCombat {

    private RoomCombat() {
    }

    /** Vừa bước vào phòng HIDDEN: có quái → COMBAT (khoá cửa, quái lao tới), không → CLEARED. */
    public static void enter(ServerPlayer player, DungeonView view, DungeonLayout.Room room) {
        ServerLevel level = player.serverLevel();
        AABB box = DungeonBuilder.roomBox(view.origin(), room);
        List<Mob> mobs = mobsOf(level, box, room);
        if (mobs.isEmpty()) {
            view.data().setState(room.id(), RoomState.CLEARED);
        } else {
            view.data().setState(room.id(), RoomState.COMBAT);
            resetRoomRunes(level, view, room);
            for (Mob mob : mobs) wake(mob, player);
            gates(level, box).forEach(g -> g.setLocked(true));
        }
        DungeonSync.sendRooms(view.data());
    }

    /**
     * Bật AI và quay hẳn về phía người chơi (đầu + thân), rồi để AI của từng loại quái tự lo.
     */
    private static void wake(Mob mob, ServerPlayer player) {
        mob.setNoAi(false);
        mob.setInvulnerable(false);
        mob.setTarget(player);
        mob.lookAt(player, 360F, 360F);
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
        if (!(mob.getMainHandItem()
                .getItem() instanceof ProjectileWeaponItem))
            mob.getNavigation().moveTo(player, 1.3);   // quái bắn xa tự chọn chỗ đứng
    }

    /** Hết quái: CLEARED, mở khoá và mở cửa. */
    public static void clear(ServerLevel level, DungeonView view, DungeonLayout.Room room) {
        if (view.data().state(room.id())
                != RoomState.COMBAT)
            return;
        view.data().setState(room.id(), RoomState.CLEARED);
        AABB box = DungeonBuilder.roomBox(
                view.origin(), room);

        for (ServerPlayer p : level.players()) {
            if (DungeonView.isPlaying(p)
                    && box.contains(
                    p.position())) {

                RuneEffects.onRoomClear(p);
            }
        }
        resetRoomRunes(level, view, room);
        RoomRewards.onRoomCleared(level, view,
                room);   // once per room,
        // persisted
        for (GateEntity g : gates(level, DungeonBuilder.roomBox(view.origin(), room))) {
            g.setLocked(false);                                    // ai cũng được bấm mở lại
            if (leadsToCleared(view, room, g)) g.setOpen(true);    // chỉ cửa sang phòng đã khám phá tự mở
        }
        DungeonSync.sendRooms(view.data());
    }

    /**
     * Cửa này dẫn sang một phòng đã CLEARED (khác phòng đang xét)?
     */
    private static boolean leadsToCleared(DungeonView view, DungeonLayout.Room room, GateEntity g) {
        boolean east = Math.floorMod(Math.round(g.getYRot() / 90F), 2) == 1;   // yaw 90/270 = cửa đông
        double dx = east ? 0.5 : 0, dz = east ? 0 : 0.5;
        DungeonLayout.Room a = roomAtBlock(view, g.getX() - dx, g.getZ() - dz);
        DungeonLayout.Room b = roomAtBlock(view, g.getX() + dx, g.getZ() + dz);
        DungeonLayout.Room other = (a != null && a.id() == room.id()) ? b : a;
        return other != null && other.id() != room.id()
                && view.data().state(other.id()) == RoomState.CLEARED;
    }

    private static DungeonLayout.Room roomAtBlock(DungeonView view, double x, double z) {
        return view.roomAtChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);   // 16 block = 1 chunk = 1 ô
    }
    /** Số quái còn sống của phòng, không tính 'except' (con đang chết). */
    public static int aliveExcept(ServerLevel level, DungeonView view, DungeonLayout.Room room, Mob except) {
        AABB box = DungeonBuilder.roomBox(view.origin(), room);
        return (int) mobsOf(level, box, room).stream().filter(m -> m != except).count();
    }

    private static List<Mob> mobsOf(ServerLevel level, AABB box, DungeonLayout.Room room) {
        String tag = RoomTag.of(room);
        return level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.getTags().contains(tag));
    }

    private static List<GateEntity> gates(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(GateEntity.class, box.inflate(1));   // gate nằm trên mép phòng
    }

    private static void resetRoomRunes(
            ServerLevel level,
            DungeonView view,
            DungeonLayout.Room room) {

        AABB box = DungeonBuilder.roomBox(
                view.origin(), room);

        level.players().stream()
                .filter(p -> box.contains(
                        p.position()))
                .forEach(
                        RuneEffects::resetCombat);
    }
}
