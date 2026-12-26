package net.susu609.the8dungeon.event;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.BowItem;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class BowHandler {
    private static final double
            FULL_DRAW_STRENGTH = 5.0D;

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {

        if (!(event.getBow().getItem() instanceof BowItem)) {
            return;
        }

        AttributeInstance str = event.getEntity()
                .getAttribute(ModAttributesRegistry.STR.get());

        if (str == null) return;

        event.setCharge(
                Math.min(event.getCharge(),
                        maxCharge(
                                str.getValue())));
    }

    /**
     * Charge ticks this strength can use: full
     * draw (20) from FULL_DRAW_STRENGTH up.
     * Solves
     * vanilla BowItem.getPowerForTime for
     * the ticks.
     */
    private static int maxCharge(
            double strength) {
        double maxPower = Math.min(1.0D,
                strength / FULL_DRAW_STRENGTH);
        return (int) Math.floor(20.0D *
                (Math.sqrt(1.0D +
                        3.0D * maxPower) -
                        1.0D));
    }
}