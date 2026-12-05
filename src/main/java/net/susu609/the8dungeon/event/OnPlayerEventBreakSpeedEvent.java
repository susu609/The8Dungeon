package net.susu609.the8dungeon.event;

import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.dungeon.DungeonPots;

@Mod.EventBusSubscriber(modid = "susu609", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class OnPlayerEventBreakSpeedEvent {

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (DungeonPots.isBreakable(
                event.getState()))
            return;   // only exceptions:
        // pots and plants
        // break in one hit
        event.setNewSpeed(0.0F);
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (DungeonPots.isBreakable(
                event.getState()))
            return;   // DungeonPots handles
        // it (cancels, rolls loot)
        event.setCanceled(true);
    }
}