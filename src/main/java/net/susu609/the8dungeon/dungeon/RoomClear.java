package net.susu609.the8dungeon.dungeon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Quái của phòng chết → kiểm tra phòng hết quái chưa, NGAY lúc đó (không cần đếm tick).
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class RoomClear {

    private RoomClear() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMobDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return;
        // Completion is checked after the split, not while the parent is dying.
        if (mob instanceof Slime slime && slime.getSize() > 1) return;
        tryClear(level, mob);
    }

    public static void tryClear(ServerLevel level, Mob mob) {
        Integer id = RoomTag.roomIdOf(mob);
        if (id == null) return;
        DungeonView view = DungeonView.of(level);
        if (view == null || view.data().state(id) != RoomState.COMBAT) return;
        DungeonLayout.Room room = view.room(id);
        if (room == null) return;

        // Lúc event chạy, con vừa chết vẫn isAlive() → loại nó ra khi đếm.
        if (RoomCombat.aliveExcept(level, view, room, mob) > 0) return;
        RoomCombat.clear(level, view, room);
    }
}
