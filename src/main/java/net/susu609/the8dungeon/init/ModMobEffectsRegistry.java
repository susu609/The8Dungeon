package net.susu609.the8dungeon.init;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.effect.StackingMobEffect;

public class ModMobEffectsRegistry {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Susu609Mod.MODID);

    /** Example stacking effect: 0.5 damage per stack each second, max 10. */
    public static final RegistryObject<StackingMobEffect> BLEEDING =
            EFFECTS.register("bleeding", () -> new StackingMobEffect(
                    MobEffectCategory.HARMFUL, 0x8A0303, 10, 20) {
                @Override
                protected void onDecayTick(LivingEntity entity, int stacks) {
                    entity.hurt(entity.damageSources().magic(), 0.5F * stacks);
                }
            });

    /**
     * Burn: 0.4 damage per stack each second, no gameplay cap.
     * 256 is the technical limit (amplifier is sent as a byte).
     */
    public static final RegistryObject<StackingMobEffect> BURN =
            EFFECTS.register("burn", () -> new StackingMobEffect(
                    MobEffectCategory.HARMFUL, 0xE25822, 256, 20) {
                @Override
                protected void onDecayTick(LivingEntity entity, int stacks) {
                    entity.hurt(entity.damageSources().onFire(), 0.4F * stacks);
                }
            });

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
    }
}
