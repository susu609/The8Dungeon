package net.susu609.the8dungeon.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * One class for the three Burn particles;
 * {@link Kind} sets motion,
 * lifetime and whether the particle is
 * fullbright.
 */
public class BurnParticle
        extends TextureSheetParticle {
    /**
     * Packed light 15/15: ignores world
     * light, so it looks emissive.
     */
    private static final int FULLBRIGHT =
            0xF000F0;
    private final Kind kind;
    private final SpriteSet sprites;
    private final float startSize;
    protected BurnParticle(ClientLevel level,
                           double x, double y,
                           double z,
                           double vx, double vy,
                           double vz,
                           Kind kind,
                           SpriteSet sprites) {
        super(level, x, y, z);
        this.kind = kind;
        this.sprites = sprites;
        this.hasPhysics = false;
        switch (kind) {
            case EMBER -> {
                // slow upward drift with a
                // little sideways wobble
                this.xd = vx +
                        (random.nextDouble() -
                                0.5) * 0.02;
                this.yd = vy + 0.03 +
                        random.nextDouble() *
                                0.03;
                this.zd = vz +
                        (random.nextDouble() -
                                0.5) * 0.02;
                this.friction = 0.94F;
                this.gravity = -0.01F;
                this.lifetime =
                        18 + random.nextInt(14);
                this.quadSize = 0.06F +
                        random.nextFloat() *
                                0.04F;
            }
            case SPARK -> {
                // velocity comes from
                // ServerLevel.sendParticles
                this.xd = vx;
                this.yd = vy + 0.05;
                this.zd = vz;
                this.friction = 0.86F;
                this.gravity = 0.4F;
                this.lifetime =
                        6 + random.nextInt(6);
                this.quadSize = 0.05F +
                        random.nextFloat() *
                                0.03F;
            }
            case ASH -> {
                this.xd = vx +
                        (random.nextDouble() -
                                0.5) * 0.01;
                this.yd = vy + 0.015 +
                        random.nextDouble() *
                                0.015;
                this.zd = vz +
                        (random.nextDouble() -
                                0.5) * 0.01;
                this.friction = 0.96F;
                this.gravity = -0.002F;
                this.lifetime =
                        35 + random.nextInt(25);
                this.quadSize = 0.12F +
                        random.nextFloat() *
                                0.08F;
                this.alpha = 0.55F;
            }
        }
        this.startSize = quadSize;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        setSpriteFromAge(sprites);
        float t = (float) age / lifetime;
        if (kind == Kind.ASH) {
            alpha = 0.55F * (1F - t);
            quadSize =
                    startSize * (1F + t * 0.6F);
        } else {
            // fade out in the last 40% of
            // life and shrink
            alpha = t < 0.6F ? 1F :
                    Mth.clamp((1F - t) / 0.4F,
                            0F, 1F);
            quadSize =
                    startSize * (1F - t * 0.5F);
        }
    }

    @Override
    public int getLightColor(
            float partialTick) {
        return kind == Kind.ASH ?
                super.getLightColor(
                        partialTick) :
                FULLBRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public enum Kind {EMBER, SPARK, ASH}

    public record Provider(SpriteSet sprites,
                           Kind kind)
            implements
            ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x, double y, double z,
                double vx, double vy,
                double vz) {
            return new BurnParticle(level, x, y,
                    z, vx, vy, vz, kind,
                    sprites);
        }
    }
}
