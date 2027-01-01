package net.susu609.the8dungeon.dungeon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

import java.util.Collection;

/**
 * Ends the run when the last living player
 * dies, or when the party leaves through the
 * exit (BossExit).
 * An earlier death only makes that player fall.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class RunEnd {

    private RunEnd() {
    }

    // LOWEST: a listener that cancels the death runs first, and then this one is skipped.
    // A totem is used before this event, so a saved player never gets here.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer dead)) return;
        DungeonSavedData data = DungeonSavedData.get(dead.serverLevel());
        Collection<ServerPlayer> online = dead.server.getPlayerList().getPlayers();
        if (!endsRun(data, dead, online)) {
            // Outside a run, or for a creative or watching player, vanilla death applies.
            if (data.playable() && !data.runOver() && FallenPlayers.isParticipant(dead)) {
                event.setCanceled(true);
                FallenPlayers.fall(dead);
            }
            return;
        }
        data.endRun(dead.getCombatTracker().getDeathMessage());
        online.forEach(DungeonSync::sendRunOver);
    }

    /**
     * The whole party left through the exit
     * of the boss room.
     */
    static void win(ServerLevel level) {
        DungeonSavedData data =
                DungeonSavedData.get(level);
        if (data.runOver()) return;
        data.winRun(
                level.getServer().overworld()
                        .getGameTime());
        level.getServer().getPlayerList()
                .getPlayers().forEach(
                        DungeonSync::sendRunOver);
    }

    /**
     * True when {@code dead} was a participant and no other online participant is alive.
     */
    public static boolean endsRun(DungeonSavedData data, ServerPlayer dead, Collection<ServerPlayer> online) {
        if (!data.playable() || !FallenPlayers.isParticipant(dead)) return false;
        return online.stream().noneMatch(p -> p != dead && FallenPlayers.isParticipant(p) && p.isAlive());
    }
}
