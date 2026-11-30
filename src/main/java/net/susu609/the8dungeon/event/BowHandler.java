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

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {

        if (!(event.getBow().getItem() instanceof BowItem)) {
            return;
        }

        AttributeInstance str = event.getEntity()
                .getAttribute(ModAttributesRegistry.STR.get());

        if (str == null) return;

        double strength = str.getValue();
        double requiredStrength = 5.0D;

        double maxPower = Math.min(
                1.0D,
                strength / requiredStrength
        );

        int maxCharge = (int) Math.floor(
                20.0D * (Math.sqrt(1.0D + 3.0D * maxPower) - 1.0D)
        );

        event.setCharge(
                Math.min(event.getCharge(), maxCharge)
        );
    }
}