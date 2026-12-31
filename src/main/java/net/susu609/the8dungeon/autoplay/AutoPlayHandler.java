package net.susu609.the8dungeon.autoplay;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Feeds game events to the auto play session. Does nothing while none is running.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class AutoPlayHandler {

    private AutoPlayHandler() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) AutoPlay.tick();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        AutoPlay.abandon();
    }

    // LOWEST: the final amount, after armor and Runes. A killing blow counts only the health left.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        AutoPlay.onDamage(event.getEntity(), event.getSource(),
                Math.min(event.getAmount(), event.getEntity().getHealth()));
    }

    // LOW: before RunEnd (LOWEST), so the death of a bot never ends the run of the people online.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        AutoPlay.onMobDeath(event.getEntity());
        if (!AutoPlay.isBot(event.getEntity())) return;
        event.setCanceled(true);
        AutoPlay.onBotDeath(event.getSource());
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (AutoPlay.isBot(event.getEntity())) AutoPlay.note("PICKUP", event.getStack().toString());
    }
}
