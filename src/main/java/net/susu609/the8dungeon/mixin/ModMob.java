package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
public abstract class ModMob {

    @ModifyExpressionValue(
            method = "doHurtTarget",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Mob;getAttributeValue(Lnet/minecraft/world/entity/ai/attributes/Attribute;)D",
                    ordinal = 0
            )
    )
    private double susu609$modifyAttackDamage(double original) {
        Mob mob = (Mob) (Object) this;

        return CombatDamage.calculateMelee(mob, original);
    }
}