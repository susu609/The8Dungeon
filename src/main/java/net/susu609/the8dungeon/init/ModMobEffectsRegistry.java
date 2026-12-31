package net.susu609.the8dungeon.init;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.particle.BurnVisuals;
import net.susu609.the8dungeon.effect.StackingMobEffect;

public class ModMobEffectsRegistry {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, Susu609Mod.MODID);

    /**
     * Damage of one stack, each second.
     */
    public static final float BLEEDING_DAMAGE =
            0.5F, BURN_DAMAGE = 0.4F;

    /**
     * Max 10 stacks.
     */
    public static final RegistryObject<StackingMobEffect> BLEEDING =
            EFFECTS.register("bleeding", () -> new StackingMobEffect(
                    MobEffectCategory.HARMFUL, 0x8A0303, 10, 20) {
                @Override
                protected void onDecayTick(LivingEntity entity,
                                           int stacks) {
                    entity.hurt(
                            entity.damageSources()
                                    .magic(),
                            BLEEDING_DAMAGE * stacks);
                }
            });

    /**
     * Burn: no gameplay cap.
     * 256 is the technical limit (amplifier is sent as a byte).
     */
    public static final RegistryObject<StackingMobEffect> BURN =
            EFFECTS.register("burn", () -> new StackingMobEffect(
                    MobEffectCategory.HARMFUL, 0xE25822, 256, 20) {
                @Override
                protected void onDecayTick(LivingEntity entity,
                                           int stacks) {
                    entity.hurt(
                            entity.damageSources()
                                    .onFire()
                            ,
                            BURN_DAMAGE * stacks);
                    // visual only: Burn
                    // Spark burst, spawned
                    // on clients
                    if (entity.level() instanceof ServerLevel server)
                        server.sendParticles(
                                ModParticlesRegistry.BURN_SPARK.get(),
                                entity.getX(),
                                entity.getY(
                                        0.5),
                                entity.getZ(),
                                BurnVisuals.sparksPerHit(
                                        stacks),
                                entity.getBbWidth() *
                                        0.3,
                                entity.getBbHeight() *
                                        0.25,
                                entity.getBbWidth() *
                                        0.3,
                                0.12);
                }
            }.hideVanillaParticles());
            // own visuals: BurnEffectVisuals

    public static void register(IEventBus bus) {
        EFFECTS.register(bus);
    }
}
