package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.susu609.the8dungeon.world.combat.Stun;

import java.util.List;

/** Stuns and slows every enemy around. The closer it stands, the longer both last. */
public final class RustyBell {
    public static final int RADIUS = 6;
    /** Ticks next to the player and at the edge of the radius. */
    public static final int STUN_NEAR = 20,
            STUN_FAR = 6;
    public static final int SLOW_NEAR = 80,
            SLOW_FAR = 20;
    /** Slowness II. */
    private static final int SLOW_AMPLIFIER = 1;
    /**
     * Vanilla Slowness: 15% per level.
     */
    public static final int SLOW_PERCENT =
            15 * (SLOW_AMPLIFIER + 1);

    private RustyBell() {
    }

    public static boolean activate(ServerPlayer player) {
        List<Mob> enemies = RelicTargets.around(player, RADIUS);
        if (enemies.isEmpty()) return RelicItem.refuse(player, "no_enemies");
        enemies.forEach(enemy -> ringAt(enemy, enemy.distanceTo(player) / RADIUS));
        player.level().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS,
                2F, 0.7F);
        player.serverLevel().sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 1.2, player.getZ(),
                8, RADIUS / 3.0, 0.4, RADIUS / 3.0, 0);
        return true;
    }

    /** far: 0 next to the player, 1 at the edge. */
    private static void ringAt(Mob enemy, float far) {
        Stun.stun(enemy, Math.round(Mth.lerp(far, STUN_NEAR, STUN_FAR)));
        enemy.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                Math.round(Mth.lerp(far, SLOW_NEAR, SLOW_FAR)), SLOW_AMPLIFIER));
    }
}
