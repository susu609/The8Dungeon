package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

import java.util.Map;
import java.util.WeakHashMap;

/** For a moment, projectiles that would hit the player fly back at whoever shot them. */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class PocketMirror {
    private static final int TICKS = 10;
    /** Fall of an arrow after n ticks is about this times n squared. */
    private static final double ARROW_DROP = 0.025;
    /** Game time at which the mirror goes down. */
    private static final Map<Player, Long> UNTIL = new WeakHashMap<>();

    private PocketMirror() {
    }

    public static boolean activate(ServerPlayer player) {
        UNTIL.put(player, player.level().getGameTime() + TICKS);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE,
                SoundSource.PLAYERS, 1F, 1.5F);
        player.serverLevel().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(),
                10, 0.5, 0.6, 0.5, 0.01);
        return true;
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)) return;
        if (UNTIL.getOrDefault(player, 0L) < player.level().getGameTime()) return;
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() instanceof Player) return;
        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        reflect(player, projectile);
    }

    private static void reflect(ServerPlayer player, Projectile projectile) {
        Vec3 back = directionBack(projectile);
        double speed = projectile.getDeltaMovement().length();
        projectile.setDeltaMovement(back.scale(speed));
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        takeOver(player, projectile);
        // Fireballs accelerate on their own along this vector.
        if (projectile instanceof AbstractHurtingProjectile ball) {
            ball.xPower = back.x * 0.1;
            ball.yPower = back.y * 0.1;
            ball.zPower = back.z * 0.1;
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 1.5F, 1.8F);
    }

    /** The shot now counts as the player's; a mob's arrow still cannot be picked up. */
    private static void takeOver(ServerPlayer player, Projectile projectile) {
        if (!(projectile instanceof AbstractArrow arrow)) {
            projectile.setOwner(player);
            return;
        }
        AbstractArrow.Pickup pickup = arrow.pickup;
        arrow.setOwner(player);
        arrow.pickup = pickup;
    }

    /** At the living shooter, else straight back. */
    private static Vec3 directionBack(Projectile projectile) {
        Vec3 motion = projectile.getDeltaMovement();
        Entity shooter = projectile.getOwner();
        if (shooter == null || !shooter.isAlive()) return motion.reverse().normalize();
        Vec3 way = RelicTargets.middle(shooter).subtract(projectile.position());
        double ticks = way.length() / Math.max(0.1, motion.length());
        double drop = projectile instanceof AbstractArrow ? ARROW_DROP * ticks * ticks : 0;
        return way.add(0, drop, 0).normalize();
    }
}
