package net.susu609.the8dungeon.world.combat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

public final class CombatDamage {

    private CombatDamage() {}

    public static double calculateMelee(
            LivingEntity attacker,
            double baseDamage
    ) {
        AttributeInstance str =
                attacker.getAttribute(
                        ModAttributesRegistry.STR.get()
                );

        if (str == null) return baseDamage;

        double strength = str.getValue();

        if (strength == 5.0D || baseDamage <= 0.0D) {
            return baseDamage;
        }

        double scaling = getMeleeScaling(
                attacker.getMainHandItem()
        );

        double bonus = (strength - 5.0D) * scaling;
        return Math.max(0.1D, baseDamage + bonus);
    }
    private static double getMeleeScaling(ItemStack stack) {

        if (stack.getItem() instanceof AxeItem) {
            return 0.50D;
        }

        if (stack.getItem() instanceof SwordItem) {
            return 0.25D;
        }

        return 0.25D;
    }

    /**
     * Stamina mỗi đòn = base × (1 + 0,08×
     * (STR−5)) × (1 − 0,05×(DEX−5)), kẹp
     * trong [0,5×base, 2×base].
     */
    public static float attackStaminaCost(
            LivingEntity attacker, float base) {
        double str = statValue(attacker,
                ModAttributesRegistry.STR.get());
        double dex = statValue(attacker,
                ModAttributesRegistry.DEX.get());

        double cost = base *
                (1.0D + 0.08D * (str - 5.0D)) *
                (1.0D - 0.05D * (dex - 5.0D));
        return (float) Math.max(0.5D * base,
                Math.min(2.0D * base, cost));
    }

    /**
     * Movement kept right after a swing: the
     * weapon sets the base (axe 0.5, others
     * 0.6), then each point above 5 adds 0.02
     * (SPD) or 0.01 (STR, DEX). Kept in
     * [0.4, 0.76]: from 0.8 up the player
     * could sprint again during the slow.
     */
    public static float attackMoveFactor(
            LivingEntity attacker) {
        double base = attacker.getMainHandItem()
                .getItem() instanceof AxeItem
                ? 0.5D : 0.6D;
        double spd = statValue(attacker,
                ModAttributesRegistry.SPD.get());
        double str = statValue(attacker,
                ModAttributesRegistry.STR.get());
        double dex = statValue(attacker,
                ModAttributesRegistry.DEX.get());

        double factor = base
                + 0.02D * (spd - 5.0D)
                + 0.01D * (str - 5.0D)
                + 0.01D * (dex - 5.0D);
        return (float) Math.max(0.4D,
                Math.min(0.76D, factor));
    }

    private static double statValue(
            LivingEntity entity,
            net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        AttributeInstance instance =
                entity.getAttribute(attribute);
        return instance == null ? 5.0D :
                instance.getValue();
    }
}
