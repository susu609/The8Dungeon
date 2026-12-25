package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

    // Reuse the existing encounter. Never
    // reopen the gate, respawn mobs or roll
    // rewards.
    public static boolean tryJoin(
            ServerPlayer player,
            GateEntity gate) {
        if (!gate.isLocked() ||
                !gate.isAlive() ||
                player.level() != gate.level()
                || !player.isAlive() ||
                player.isPassenger() ||
                !DungeonView.isPlaying(player)
                || player.distanceToSqr(gate) >
                25 ||
                !player.hasLineOfSight(gate))
            return false;
        ServerLevel level =
                player.serverLevel();
        DungeonView view =
                DungeonView.of(level);
        if (view == null) return false;
        DungeonLayout.Room from =
                view.roomAtChunk(
                        player.getBlockX() >> 4,
                        player.getBlockZ() >>
                                4);
        if (from == null) return false;
        for (DungeonLayout.Door door :
                view.layout()
                .doors()) {
            int next = door.oppositeRoom(
                    from.id());
            if (next < 0 || !view.data()
                    .state(from.id())
                    .allowsReinforcementTo(
                            view.data()
                                    .state(next)))
                continue;
            Vec3 center =
                    DungeonBuilder.doorCenter(
                            door,
                            view.origin());
            if (gate.position()
                    .distanceToSqr(center) >
                    0.01) continue;
            DungeonLayout.Room room =
                    view.room(next);
            if (room == null) return false;
            Vec3 landing =
                    landingNearGate(player,
                            DungeonBuilder.roomBox(
                                    view.origin(),
                                    room),
                            center);
            if (landing == null) return false;
            player.teleportTo(landing.x,
                    landing.y, landing.z);
            RuneEffects.resetCombat(player);
            return true;
        }
        return false;
    }

    private static Vec3 landingNearGate(
            ServerPlayer player, AABB room,
            Vec3 gate) {
        ServerLevel level =
                player.serverLevel();
        Vec3 best = null;
        double nearest =
                Double.POSITIVE_INFINITY;
        for (int x = (int) room.minX + 2;
             x < room.maxX - 2; x++) {
            for (int z = (int) room.minZ + 2;
                 z < room.maxZ - 2; z++) {
                Vec3 feet = new Vec3(x + 0.5,
                        gate.y, z + 0.5);
                double distance =
                        feet.distanceToSqr(
                                gate);
                if (distance >= nearest)
                    continue;
                BlockPos pos =
                        BlockPos.containing(
                                feet);
                if (!RoomRewards.isFreeWalkableCell(
                        level, pos)) continue;
                best = feet;
                nearest = distance;
            }
        }
        return best;
    }

    /** Vừa bước vào phòng HIDDEN: có quái → COMBAT (khoá cửa, quái lao tới), không → CLEARED. */
    public static void enter(ServerPlayer player, DungeonView view, DungeonLayout.Room room) {
        if (!DungeonView.isPlaying(player) || view.data().state(room.id()) != RoomState.HIDDEN) return;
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
        // After the clear bonuses, so a returning player has exactly the revive health.
        // A burning mob may die after the last player: that must not undo the end of the run.
        if (!view.data().runOver())
            FallenPlayers.reviveAll(level, view, room);
        RoomRewards.onRoomCleared(level, view,
                room);   // once per room,
        // persisted
        for (GateEntity g : gates(level, DungeonBuilder.roomBox(view.origin(), room))) {
            if (neighborState(view, room, g) == RoomState.COMBAT) {
                g.setLocked(true);
                continue;
            }
            g.setLocked(false);                                    // ai cũng được bấm mở lại
            if (leadsToCleared(view, room, g)) g.setOpen(true);    // chỉ cửa sang phòng đã khám phá tự mở
        }
        DungeonSync.sendRooms(view.data());
    }

    /**
     * Cửa này dẫn sang một phòng đã CLEARED (khác phòng đang xét)?
     */
    private static boolean leadsToCleared(DungeonView view, DungeonLayout.Room room, GateEntity g) {
        return neighborState(view, room, g) == RoomState.CLEARED;
    }

    private static RoomState neighborState(DungeonView view, DungeonLayout.Room room, GateEntity g) {
        boolean east = Math.floorMod(Math.round(g.getYRot() / 90F), 2) == 1;   // yaw 90/270 = cửa đông
        double dx = east ? 0.5 : 0, dz = east ? 0 : 0.5;
        DungeonLayout.Room a = roomAtBlock(view, g.getX() - dx, g.getZ() - dz);
        DungeonLayout.Room b = roomAtBlock(view, g.getX() + dx, g.getZ() + dz);
        DungeonLayout.Room other = (a != null && a.id() == room.id()) ? b : a;
        return other != null && other.id() != room.id() ? view.data().state(other.id()) : RoomState.HIDDEN;
    }

    private static DungeonLayout.Room roomAtBlock(DungeonView view, double x, double z) {
        return view.roomAtChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);   // 16 block = 1 chunk = 1 ô
    }
    /** Số quái còn sống của phòng, không tính 'except' (con đang chết). */
    public static int aliveExcept(ServerLevel level, DungeonView view, DungeonLayout.Room room, Mob except) {
        AABB box = DungeonBuilder.roomBox(view.origin(), room);
        return level.getEntitiesOfClass(Mob.class, box, mob -> mob != except
                && mob.getTags().contains(RoomTag.of(room)) && blocksClear(mob)).size();
    }

    /** A dying large slime is a threat until vanilla finishes creating its children. */
    public static boolean blocksClear(Mob mob) {
        return !mob.isRemoved() && (mob.isAlive()
                || mob instanceof Slime slime && slime.getSize() > 1 && slime.isDeadOrDying());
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
