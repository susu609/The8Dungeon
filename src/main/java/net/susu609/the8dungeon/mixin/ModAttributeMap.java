package net.susu609.the8dungeon.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.rune.RuneEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AttributeMap.class)
public abstract class ModAttributeMap implements DerivedStatHandler.EntityOwner {

    @Unique
    private LivingEntity susu609$owner;

    @Override
    public void susu609$setOwner(LivingEntity entity) {
        this.susu609$owner = entity;
    }

    @Inject(method = "onAttributeModified", at = @At("TAIL"))
    private void susu609$onStatChanged(
            AttributeInstance instance,
            CallbackInfo ci
    ) {
        if (!ModAttributesRegistry.CON.isPresent()) return;

        var attribute = instance.getAttribute();
        LivingEntity owner = this.susu609$owner;

        // STR..LCK đổi -> Rune stat cần tính
        // lại (RuneEffects tự chống tái nhập
        // và gộp theo tick).
        if (owner != null &&
                !owner.level().isClientSide() &&
                (attribute ==
                        ModAttributesRegistry.STR.get()
                        || attribute ==
                        ModAttributesRegistry.DEX.get() ||
                        attribute ==
                                ModAttributesRegistry.CON.get()
                        || attribute ==
                        ModAttributesRegistry.INT.get() ||
                        attribute ==
                                ModAttributesRegistry.SPD.get()
                        || attribute ==
                        ModAttributesRegistry.CHA.get() ||
                        attribute ==
                                ModAttributesRegistry.LCK.get())) {
            RuneEffects.onStatChanged(owner);
        }

        if (attribute != ModAttributesRegistry.CON.get()
                && attribute != ModAttributesRegistry.CHA.get()
                && attribute != ModAttributesRegistry.INT.get()
                && attribute != ModAttributesRegistry.SPD.get()) {
            return;
        }

        LivingEntity entity = this.susu609$owner;

        if (entity == null) return;
        if (entity.level().isClientSide()) return;

        Susu609Mod.queueServerWork(0,
                () -> DerivedStatHandler.updateDerivedStats(entity));
    }
}

