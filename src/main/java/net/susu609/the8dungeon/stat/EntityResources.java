package net.susu609.the8dungeon.stat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.rune.RuneEffectType;
import net.susu609.the8dungeon.rune.RuneEffects;

public final class EntityResources {

    private static final String ROOT = "susu609_resources";

    private EntityResources() {
    }

    private static CompoundTag data(LivingEntity entity) {
        CompoundTag root = entity.getPersistentData();

        if (!root.contains(ROOT)) {
            root.put(ROOT, new CompoundTag());
        }

        return root.getCompound(ROOT);
    }

    private static float attribute(
            LivingEntity entity, Attribute attribute
    ) {
        var instance = entity.getAttribute(attribute);

        return instance == null
                ? 0F
                : (float) instance.getValue();
    }

    public static float getMaxMana(LivingEntity entity) {
        return attribute(
                entity, ModAttributesRegistry.MAX_MANA.get()
        );
    }

    public static float getMaxStamina(LivingEntity entity) {
        return attribute(
                entity, ModAttributesRegistry.MAX_STAMINA.get()
        );
    }

    public static float getMana(LivingEntity entity) {
        CompoundTag tag = data(entity);
        float max = getMaxMana(entity);

        return tag.contains("Mana")
                ? Mth.clamp(tag.getFloat("Mana"), 0F, max)
                : max;
    }

    public static float getStamina(LivingEntity entity) {
        CompoundTag tag = data(entity);
        float max = getMaxStamina(entity);

        return tag.contains("Stamina")
                ? Mth.clamp(tag.getFloat("Stamina"), 0F, max)
                : max;
    }

    public static void setMana(
            LivingEntity entity, float value
    ) {
        if (entity.level().isClientSide()) return;
        if (!Float.isFinite(value)) return;

        data(entity).putFloat(
                "Mana",
                Mth.clamp(value, 0F, getMaxMana(entity))
        );
    }

    public static void setStamina(
            LivingEntity entity, float value
    ) {
        if (entity.level().isClientSide()) return;
        if (!Float.isFinite(value)) return;

        data(entity).putFloat(
                "Stamina",
                Mth.clamp(value, 0F, getMaxStamina(entity))
        );
    }

    public static boolean consumeMana(
            LivingEntity entity, float cost
    ) {
        if (entity.level().isClientSide()) return false;
        if (!Float.isFinite(cost) || cost <= 0) return false;

        float mana = getMana(entity);

        if (mana < cost) return false;

        setMana(entity, mana - cost);

        // 60 tick = 3 giây.
        data(entity).putInt("ManaDelay", 60);

        return true;
    }

    public static boolean consumeStamina(
            LivingEntity entity, float cost) {

        if (entity.level().isClientSide())
            return false;

        if (!Float.isFinite(cost) || cost <= 0)
            return false;

        cost *=
                (float) RuneEffects.passiveMultiplier(
                        entity,
                        RuneEffectType.STAMINA_COST,
                        true
                );

        if (!Float.isFinite(cost) || cost < 0)
            return false;

        if (cost == 0)
            return true;

        float stamina = getStamina(entity);

        if (stamina < cost)
            return false;

        setStamina(entity, stamina - cost);

        data(entity).putInt("StaminaDelay", 20);

        return true;
    }

    private static boolean canRegenerate(
            CompoundTag tag, String key
    ) {
        int delay = tag.getInt(key);

        if (delay > 0) {
            tag.putInt(key, delay - 1);
            return false;
        }

        return true;
    }

    public static void tick(LivingEntity entity) {
        if (entity.level().isClientSide()) return;

        CompoundTag tag = data(entity);

        float mana = getMana(entity);
        float stamina = getStamina(entity);

        if (canRegenerate(tag, "ManaDelay")) {
            mana += attribute(
                    entity, ModAttributesRegistry.MANA_REGEN.get()
            ) / 20F;
        }

        if (canRegenerate(tag, "StaminaDelay")) {
            stamina += attribute(
                    entity, ModAttributesRegistry.STAMINA_REGEN.get()
            ) / 20F;
        }

        setMana(entity, mana);
        setStamina(entity, stamina);
    }
}