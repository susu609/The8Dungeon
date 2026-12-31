package net.susu609.the8dungeon.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class DerivedStatHandler {
    /**
     * What one point of a stat gives.
     * Regeneration is per second.
     */
    public static final double HEALTH_PER_CON =
            4, STAMINA_PER_CON = 4,
            MANA_PER_CHA = 4;
    public static final double
            MANA_REGEN_PER_INT = 0.2,
            STAMINA_REGEN_PER_SPD = 0.8;

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;

        if (event.getEntity() instanceof LivingEntity entity) {
            ((EntityOwner) entity.getAttributes()).susu609$setOwner(entity);

            Susu609Mod.queueServerWork(0, () -> updateDerivedStats(entity));
        }
    }

    public static void updateMaxHealth(LivingEntity entity) {
        if (entity.isRemoved()) return;
        if (entity.level().isClientSide()) return;

        AttributeInstance con = entity.getAttribute(ModAttributesRegistry.CON.get());

        AttributeInstance maxHealth = entity.getAttribute(Attributes.MAX_HEALTH);

        if (con == null || maxHealth == null)
            return;

        double newMaxHealth = Math.max(1.0D,
                con.getValue() * HEALTH_PER_CON);

        if (maxHealth.getBaseValue() != newMaxHealth) {
            maxHealth.setBaseValue(newMaxHealth);
        }

        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    public static void updateDerivedStats(LivingEntity entity) {
        if (entity.isRemoved()) return;
        if (entity.level().isClientSide()) return;

        updateMaxHealth(entity);

        double cha = getValue(entity, ModAttributesRegistry.CHA.get());
        double intel = getValue(entity, ModAttributesRegistry.INT.get());
        double con = getValue(entity, ModAttributesRegistry.CON.get());
        double spd = getValue(entity, ModAttributesRegistry.SPD.get());

        setBase(entity,
                ModAttributesRegistry.MAX_MANA.get(),
                cha * MANA_PER_CHA);
        setBase(entity,
                ModAttributesRegistry.MANA_REGEN.get(),
                intel * MANA_REGEN_PER_INT);

        setBase(entity,
                ModAttributesRegistry.MAX_STAMINA.get(),
                con * STAMINA_PER_CON);
        setBase(entity,
                ModAttributesRegistry.STAMINA_REGEN.get(),
                spd * STAMINA_REGEN_PER_SPD);
    }

    private static double getValue(LivingEntity entity, Attribute attribute) {
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance == null ? 0 : instance.getValue();
    }

    private static void setBase(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);

        if (instance != null && instance.getBaseValue() != value) {
            instance.setBaseValue(value);
        }
    }

    public interface EntityOwner {
        void susu609$setOwner(LivingEntity entity);
    }
}
