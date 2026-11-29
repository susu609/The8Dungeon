
package net.susu609.the8dungeon.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class DerivedStatHandler {

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;

        if (event.getEntity() instanceof LivingEntity entity) {
            ((EntityOwner) entity.getAttributes())
                    .susu609$setOwner(entity);

            Susu609Mod.queueServerWork(0,
                    () -> updateMaxHealth(entity));
        }
    }

    public static void updateMaxHealth(LivingEntity entity) {
        if (entity.isRemoved()) return;
        if (entity.level().isClientSide()) return;

        Susu609Mod.LOGGER.info("Updating HP: {}", entity.getName().getString());
        AttributeInstance con =
                entity.getAttribute(ModAttributesRegistry.CON.get());

        AttributeInstance maxHealth =
                entity.getAttribute(Attributes.MAX_HEALTH);

        if (con == null || maxHealth == null) return;

        double newMaxHealth = Math.max(1.0D, con.getValue() * 4.0D);

        if (maxHealth.getBaseValue() != newMaxHealth) {
            maxHealth.setBaseValue(newMaxHealth);
        }

        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    public interface EntityOwner {
        void susu609$setOwner(LivingEntity entity);
    }
}
