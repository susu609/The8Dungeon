package net.susu609.the8dungeon.client.particle;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModParticlesRegistry;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class ModParticleProviders {
    private ModParticleProviders() {
    }

    @SubscribeEvent
    public static void register(
            RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(
                ModParticlesRegistry.BURN_EMBER.get(),
                s -> new BurnParticle.Provider(
                        s,
                        BurnParticle.Kind.EMBER));
        e.registerSpriteSet(
                ModParticlesRegistry.BURN_SPARK.get(),
                s -> new BurnParticle.Provider(
                        s,
                        BurnParticle.Kind.SPARK));
        e.registerSpriteSet(
                ModParticlesRegistry.BURN_ASH.get(),
                s -> new BurnParticle.Provider(
                        s,
                        BurnParticle.Kind.ASH));
        e.registerSpriteSet(
                ModParticlesRegistry.EMBER_BOLT.get(),
                EmberBoltParticle.Provider::new);
    }
}
