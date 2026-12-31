package net.susu609.the8dungeon.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.init.ModParticlesRegistry;

/**
 * The spark of the Ember Wand: one bright
 * dot with a short tail that bursts where it
 * lands.
 * Only a picture, the hit was already
 * decided by EmberWand. Its velocity is the
 * whole way to fly.
 */
public class EmberBoltParticle
        extends TextureSheetParticle {
    /**
     * Blocks per tick.
     */
    private static final double SPEED = 3;
    private static final float SIZE = 0.13F;
    private static final double TAIL_GAP = 1.2;
    private static final int TAIL_TICKS = 4;
    private static final int ENEMY_SPARKS = 6,
            BLOCK_SPARKS = 2;
    private static final double SPARK_SPREAD =
            0.26;
    private static final int FULLBRIGHT =
            0xF000F0;

    private final Vec3 direction;
    private final Vec3 start;
    private final double length;
    private double flown;

    protected EmberBoltParticle(
            ClientLevel level, Vec3 start,
            Vec3 way) {
        super(level, start.x, start.y, start.z);
        this.start = start;
        length = way.length();
        direction = way.normalize();
        hasPhysics = false;
        quadSize = SIZE;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (flown >= length) {
            burst();
            remove();
            return;
        }
        double next =
                Math.min(length, flown + SPEED);
        for (double at =
             (Math.floor(flown / TAIL_GAP) +
                     1) * TAIL_GAP; at <= next;
             at += TAIL_GAP)
            tail(at);
        flown = next;
        Vec3 now = start.add(
                direction.scale(flown));
        setPos(now.x, now.y, now.z);
    }

    private void tail(double at) {
        Vec3 point =
                start.add(direction.scale(at));
        Particle flame =
                Minecraft.getInstance().particleEngine.createParticle(
                        ParticleTypes.SMALL_FLAME,
                        point.x, point.y,
                        point.z, 0, 0, 0);
        if (flame != null) flame.setLifetime(
                TAIL_TICKS + random.nextInt(2));
    }

    private void burst() {
        Vec3 end = start.add(
                direction.scale(length));
        if (!level.getEntitiesOfClass(Mob.class,
                        AABB.ofSize(end, 0.5,
                                0.5, 0.5))
                .isEmpty()) {
            sparks(end.subtract(
                            direction.scale(0.35)),
                    ENEMY_SPARKS);
            return;
        }
        BlockPos behind = BlockPos.containing(
                end.add(direction.scale(0.05)));
        if (level.getBlockState(behind)
                .getCollisionShape(level,
                        behind).isEmpty())
            return;
        sparks(end, BLOCK_SPARKS);
        level.addParticle(ParticleTypes.SMOKE,
                end.x, end.y, end.z, 0, 0.02,
                0);
    }

    private void sparks(Vec3 at, int count) {
        for (int i = 0; i < count; i++)
            level.addParticle(
                    ModParticlesRegistry.BURN_SPARK.get(),
                    at.x, at.y, at.z,
                    -direction.x * 0.1 +
                            (random.nextDouble() -
                                    0.5) *
                                    SPARK_SPREAD,
                    -direction.y * 0.1 +
                            random.nextDouble() *
                                    SPARK_SPREAD /
                                    2,
                    -direction.z * 0.1 +
                            (random.nextDouble() -
                                    0.5) *
                                    SPARK_SPREAD);
    }

    @Override
    public int getLightColor(
            float partialTick) {
        return FULLBRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public record Provider(SpriteSet sprites)
            implements
            ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level, double x,
                double y, double z,
                double wayX, double wayY,
                double wayZ) {
            EmberBoltParticle bolt =
                    new EmberBoltParticle(level,
                            new Vec3(x, y, z),
                            new Vec3(wayX, wayY,
                                    wayZ));
            bolt.pickSprite(sprites);
            return bolt;
        }
    }
}
