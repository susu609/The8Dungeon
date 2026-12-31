package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.world.combat.Stun;

/** Pulls the enemy in the crosshair to the player and stuns it, if its CON is not above the player's STR. */
public final class IronHook {
    public static final int RANGE = 8;
    public static final int STAMINA = 4;
    /** Half a second, counted from the landing. */
    public static final int STUN_TICKS = 10;
    /** How long the pulled mob is in the air. */
    private static final int FLIGHT_TICKS = 8;
    /** The mob stops about this far from the player. */
    private static final double STOP_DISTANCE = 1.5;
    /** Start speed per block of distance: air drag eats the rest during the flight. */
    private static final double SPEED_PER_BLOCK = 0.16;
    private static final double LIFT = 0.3;

    private IronHook() {
    }

    public static boolean activate(ServerPlayer player) {
        Mob enemy = RelicTargets.aim(player, RANGE).enemy();
        if (enemy == null) return RelicItem.refuse(player, "no_target");
        if (!canPull(player, enemy))
            return RelicItem.refuse(player,
                    "too_heavy");
        if (!RelicItem.payStamina(player, STAMINA)) return false;
        RelicParticles.line(player, RelicTargets.middle(enemy), ParticleTypes.CRIT);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS,
                1F, 0.8F);
        pull(player, enemy);
        Stun.stun(enemy, FLIGHT_TICKS + STUN_TICKS);
        return true;
    }

    public static boolean canPull(Player player,
                                  Mob enemy) {
        return RelicTargets.stat(enemy, ModAttributesRegistry.CON.get())
                <= RelicTargets.stat(player,
                ModAttributesRegistry.STR.get());
    }

    private static void pull(ServerPlayer player, Mob enemy) {
        enemy.stopRiding();
        Vec3 way = player.position().subtract(enemy.position()).multiply(1, 0, 1);
        double speed = Math.max(0, way.length() - STOP_DISTANCE) * SPEED_PER_BLOCK;
        enemy.setDeltaMovement(way.normalize().scale(speed).add(0, LIFT, 0));
        enemy.setOnGround(false);
        enemy.hurtMarked = true;
    }
}
