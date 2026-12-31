package net.susu609.the8dungeon.init;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;

public class ModParticlesRegistry {
    public static final DeferredRegister<ParticleType<?>>
            PARTICLES =
            DeferredRegister.create(
                    ForgeRegistries.PARTICLE_TYPES,
                    Susu609Mod.MODID);

    /**
     * Glowing ember rising from a burning
     * entity.
     */
    public static final RegistryObject<SimpleParticleType>
            BURN_EMBER =
            PARTICLES.register("burn_ember",
                    () -> new SimpleParticleType(
                            false));
    /**
     * Fast spark burst, sent by the server
     * each time Burn deals damage.
     */
    public static final RegistryObject<SimpleParticleType>
            BURN_SPARK =
            PARTICLES.register("burn_spark",
                    () -> new SimpleParticleType(
                            false));
    /**
     * Dim ash smoke, only frequent at high
     * Burn stacks.
     */
    public static final RegistryObject<SimpleParticleType>
            BURN_ASH =
            PARTICLES.register("burn_ash",
                    () -> new SimpleParticleType(
                            false));

    /**
     * Flying spark of the Ember Wand. Shown
     * even with few particles: it is the only
     * sign of the shot.
     */
    public static final RegistryObject<SimpleParticleType>
            EMBER_BOLT =
            PARTICLES.register("ember_bolt",
                    () -> new SimpleParticleType(
                            true));

    public static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
