package net.susu609.the8dungeon.world.combat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.susu609.the8dungeon.Susu609Mod;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Stunned mobs do not walk, look around or attack. An attack already winding up is lost.
 * <p>
 * Only the goals stop: gravity, knockback, Burn and Bleeding go on. Too short to be worth saving.
 */
@EventBusSubscriber(modid = Susu609Mod.MODID)
public final class Stun {
    private static final int PARTICLE_PERIOD = 4;
    private static final List<Goal.Flag> FLAGS = List.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP);
    /** Game time at which the stun ends. */
    private static final Map<Mob, Long> UNTIL = new WeakHashMap<>();

    private Stun() {
    }

    /** A shorter stun never cuts a longer one. */
    public static void stun(Mob mob, int ticks) {
        UNTIL.merge(mob, mob.level().getGameTime() + ticks, Math::max);
        mob.goalSelector.getRunningGoals().toList().forEach(WrappedGoal::stop);
        mob.stopUsingItem();
        mob.getNavigation().stop();
        setGoalFlags(mob, false);
    }

    public static boolean isStunned(LivingEntity entity) {
        return entity instanceof Mob mob && UNTIL.getOrDefault(mob, 0L) > mob.level().getGameTime();
    }

    private static void setGoalFlags(Mob mob, boolean allowed) {
        for (Goal.Flag flag : FLAGS) mob.goalSelector.setControlFlag(flag, allowed);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !UNTIL.containsKey(mob)) return;
        boolean stunned = isStunned(mob);
        // Every tick: Mob.updateControlFlags allows them again.
        setGoalFlags(mob, !stunned);
        if (!stunned) UNTIL.remove(mob);
        else if (mob.tickCount % PARTICLE_PERIOD == 0) showStars(mob);
    }

    /** Touch damage (slimes) does not come from a goal. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getSource().getDirectEntity() instanceof Mob mob && isStunned(mob)) event.setCanceled(true);
    }

    private static void showStars(Mob mob) {
        ((ServerLevel) mob.level()).sendParticles(ParticleTypes.ENCHANTED_HIT, mob.getX(),
                mob.getY() + mob.getBbHeight() + 0.3, mob.getZ(), 2, 0.2, 0.05, 0.2, 0);
    }
}
