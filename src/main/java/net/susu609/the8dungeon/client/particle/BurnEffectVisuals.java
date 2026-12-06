package net.susu609.the8dungeon.client.particle;

import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.effect.ClientEffectStacks;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.init.ModParticlesRegistry;

/**
 * Client-only: spawns Burn Ember / Burn Ash
 * around burning entities,
 * rate from {@link BurnVisuals}. Gameplay
 * never reads anything here.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class BurnEffectVisuals {
    /**
     * No ember/ash beyond this distance from
     * the camera (blocks).
     */
    private static final double MAX_DIST_SQR =
            48 * 48;
    private static final Int2DoubleOpenHashMap
            EMBER_CARRY =
            new Int2DoubleOpenHashMap();
    private static final Int2DoubleOpenHashMap
            ASH_CARRY =
            new Int2DoubleOpenHashMap();

    private BurnEffectVisuals() {
    }

    @SubscribeEvent
    public static void onClientTick(
            TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END)
            return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused())
            return;
        Int2IntOpenHashMap burning =
                ClientEffectStacks.all(
                        ModMobEffectsRegistry.BURN.get());
        if (burning.isEmpty()) return;
        ParticleStatus setting =
                mc.options.particles().get();
        if (setting == ParticleStatus.MINIMAL)
            return;
        double scale = setting ==
                ParticleStatus.DECREASED ? 0.5 :
                1.0;
        var cam =
                mc.gameRenderer.getMainCamera()
                        .getPosition();

        var it = burning.int2IntEntrySet()
                .iterator();
        while (it.hasNext()) {
            Int2IntMap.Entry en = it.next();
            int id = en.getIntKey();
            Entity entity = level.getEntity(id);
            if (entity == null ||
                    entity.isRemoved()) {
                // entity unloaded/dead: drop
                // it so the light goes away too
                it.remove();
                EMBER_CARRY.remove(id);
                ASH_CARRY.remove(id);
                continue;
            }
            if (entity.isInvisible() ||
                    entity.distanceToSqr(cam) >
                            MAX_DIST_SQR)
                continue;
            int stacks = en.getIntValue();
            EMBER_CARRY.put(id,
                    spawn(level, entity,
                            ModParticlesRegistry.BURN_EMBER.get(),
                            EMBER_CARRY.get(id),
                            BurnVisuals.embersPerSecond(
                                    stacks) *
                                    scale));
            ASH_CARRY.put(id,
                    spawn(level, entity,
                            ModParticlesRegistry.BURN_ASH.get(),
                            ASH_CARRY.get(id),
                            BurnVisuals.ashPerSecond(
                                    stacks) *
                                    scale));
        }
    }

    /**
     * Spawns this tick's share of particles;
     * returns the new carry.
     */
    private static double spawn(
            ClientLevel level, Entity entity,
            SimpleParticleType type,
            double carry, double perSecond) {
        int n = BurnVisuals.spawnCount(carry,
                perSecond);
        RandomSource r = level.random;
        double radius =
                entity.getBbWidth() * 0.5;
        double h = entity.getBbHeight();
        Vec3 move = entity.getDeltaMovement();
        boolean moving =
                move.horizontalDistanceSqr() >
                        0.0025;
        for (int i = 0; i < n; i++) {
            // on the body surface (edge of the
            // hitbox cylinder), biased to the
            // lower body: r^1.6 favours
            // small values
            double a =
                    r.nextDouble() * Math.PI *
                            2;
            double d = radius * (0.75 +
                    r.nextDouble() * 0.25);
            double y = h * 0.85 *
                    Math.pow(r.nextDouble(),
                            1.6);
            double x = entity.getX() +
                    Math.cos(a) * d;
            double z = entity.getZ() +
                    Math.sin(a) * d;
            double vx = 0;
            double vz = 0;
            if (moving && r.nextBoolean()) {
                // short trail: spawn a bit
                // behind
                // and drift backwards
                double back = r.nextDouble();
                x -= move.x * (1 + back * 2);
                z -= move.z * (1 + back * 2);
                vx = -move.x * 0.15;
                vz = -move.z * 0.15;
            }
            level.addParticle(type, x,
                    entity.getY() + y, z, vx, 0,
                    vz);
        }
        return BurnVisuals.carryAfter(carry,
                perSecond);
    }

    @SubscribeEvent
    public static void onLogout(
            ClientPlayerNetworkEvent.LoggingOut e) {
        ClientEffectStacks.clear();
        EMBER_CARRY.clear();
        ASH_CARRY.clear();
    }
}
