package net.susu609.the8dungeon.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomTag;

/**
 * Enderman của phòng (elite) không được dịch chuyển ra khỏi phòng, nếu không phòng không bao giờ clear được.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class OnEntityTeleport {

    private OnEntityTeleport() {
    }

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        if (!(event.getEntityLiving() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        Integer id = RoomTag.roomIdOf(mob);
        if (id == null) return;                                           // enderman thường: để yên
        DungeonView view = DungeonView.of(level);
        DungeonLayout.Room room = view == null ? null : view.room(id);
        if (room == null) return;
        AABB inside = DungeonBuilder.roomBox(view.origin(), room).deflate(1, 0, 1);   // trừ tường, giữ nguyên chiều cao
        if (!inside.contains(event.getTargetX(), event.getTargetY(), event.getTargetZ())) event.setCanceled(true);
    }
}
