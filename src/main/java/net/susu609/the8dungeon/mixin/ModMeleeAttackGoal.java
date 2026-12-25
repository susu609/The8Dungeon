package net.susu609.the8dungeon.mixin;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.world.combat.MeleeCover;
import net.susu609.the8dungeon.world.entity.ai.Charger;
import net.susu609.the8dungeon.world.entity.ai.PacedMelee;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Attack rhythm for dungeon room melee mobs:
 * approach -> windup -> strike -> recovery.
 * <p>
 * Vanilla hits on the same tick the target
 * enters reach and keeps walking while it
 * attacks. Here the mob stands still during
 * windup (telegraphed by particles) and
 * recovery, and the strike only lands if the
 * target is still in reach, so stepping back
 * dodges it.
 * <p>
 * Only mobs with a room tag. Bosses/elites
 * with their own combat (Charger, e.g.
 * GraveKnight) keep vanilla behaviour.
 */
@Mixin(MeleeAttackGoal.class)
public abstract class ModMeleeAttackGoal
        implements PacedMelee {

    // Ticks. Skeletons hold a weapon, so a
    // slower, more readable swing.
    @Unique
    private static final int SKELETON_WINDUP =
            12;
    @Unique
    private static final int SKELETON_RECOVERY =
            16;
    /**
     * Approach speed factor (vanilla 1.2 ->
     * ~1.0).
     */
    @Unique
    private static final double
            SKELETON_APPROACH = 0.85D;
    @Unique
    private static final int WINDUP = 8;
    @Unique
    private static final int RECOVERY = 10;

    @Shadow
    @Final
    protected PathfinderMob mob;
    @Shadow
    private int ticksUntilNextAttack;

    @Unique
    private int susu609$windup;
    @Unique
    private int susu609$recovery;

    @Shadow
    protected abstract double getAttackReachSqr(
            LivingEntity target);

    @Shadow
    protected abstract void resetAttackCooldown();

    @Unique
    private boolean susu609$paced() {
        return RoomTag.isRoomMob(mob)
                && !(mob instanceof Charger);
    }

    @Unique
    private boolean susu609$skeleton() {
        return mob instanceof AbstractSkeleton;
    }

    /**
     * Stands still: no path, no move input.
     */
    @Unique
    private void susu609$hold() {
        mob.getNavigation().stop();
        mob.getMoveControl().setWantedPosition(
                mob.getX(), mob.getY(),
                mob.getZ(), 0.0D);
    }

    @Inject(method = "tick", at = @At("HEAD"),
            cancellable = true)
    private void susu609$phaseTick(
            CallbackInfo ci) {
        if (susu609$windup <= 0
                && susu609$recovery <= 0)
            return;
        ci.cancel();
        susu609$hold();
        // Vanilla tick is skipped, so keep the
        // cooldown running: recovery
        // overlaps it.
        ticksUntilNextAttack = Math.max(0,
                ticksUntilNextAttack - 1);
        LivingEntity target = mob.getTarget();
        if (susu609$windup > 0) {
            if (target != null)
                mob.getLookControl().setLookAt(
                        target, 30.0F, 30.0F);
            if (--susu609$windup > 0) return;
            susu609$strike(target);
            return;
        }
        susu609$recovery--;
    }

    /**
     * Swings at the end of windup; hits only
     * if the target is still in reach. The
     * cooldown starts here, so recovery runs
     * inside it.
     */
    @Unique
    private void susu609$strike(
            LivingEntity target) {
        mob.swing(InteractionHand.MAIN_HAND);
        if (target != null && target.isAlive()
                &&
                mob.getPerceivedTargetDistanceSquareForMeleeAttack(
                        target) <=
                        getAttackReachSqr(
                                target)
                && !MeleeCover.blocks(mob,
                target))
            mob.doHurtTarget(target);
        resetAttackCooldown();
        susu609$recovery = susu609$skeleton()
                ? SKELETON_RECOVERY : RECOVERY;
    }

    /**
     * Starts windup instead of hitting at once.
     */
    @Inject(method = "checkAndPerformAttack",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$startWindup(
            LivingEntity target, double distSqr,
            CallbackInfo ci) {
        if (!susu609$paced()) return;
        ci.cancel();
        if (distSqr > getAttackReachSqr(target)
                || ticksUntilNextAttack > 0
                // Keep walking around the wall
                // instead of winding up at it.
                || MeleeCover.blocks(mob, target))
            return;
        susu609$windup = susu609$skeleton()
                ? SKELETON_WINDUP : WINDUP;
        susu609$hold();
        if (mob.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.CRIT,
                    mob.getX(),
                    mob.getEyeY() + 0.4D,
                    mob.getZ(), 6, 0.2D, 0.1D,
                    0.2D, 0.05D);
    }

    /**
     * Keeps the goal alive while windup or
     * recovery runs. hold() stops navigation,
     * and vanilla canContinueToUse() (when
     * followingTargetEvenIfNotSeen is false)
     * returns !navigation.isDone(), so the goal
     * stopped on the next check, stop() reset
     * windup and the strike never came.
     * The target must still be valid: dead,
     * gone, spectator or creative cancels it.
     */
    @Inject(method = "canContinueToUse",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$keepDuringPhase(
            CallbackInfoReturnable<Boolean> cir) {
        if (susu609$windup <= 0
                && susu609$recovery <= 0)
            return;
        LivingEntity target = mob.getTarget();
        boolean valid = target != null
                && target.isAlive()
                && !target.isRemoved()
                && !(target instanceof Player p
                && (p.isSpectator()
                || p.isCreative()));
        cir.setReturnValue(valid);
    }

    @Override
    public int susu609$windupTicks() {
        return susu609$windup;
    }

    @Override
    public int susu609$recoveryTicks() {
        return susu609$recovery;
    }

    @Inject(method = "stop", at = @At("TAIL"))
    private void susu609$resetPhases(
            CallbackInfo ci) {
        susu609$windup = 0;
        susu609$recovery = 0;
    }

    @ModifyArg(method = "tick", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world" +
                    "/entity/ai/navigation" +
                    "/PathNavigation;moveTo" +
                    "(Lnet/minecraft/world" +
                    "/entity/Entity;D)Z"),
            index = 1)
    private double susu609$approachSpeed(
            double speed) {
        return susu609$paced()
                && susu609$skeleton()
                ? speed * SKELETON_APPROACH
                : speed;
    }

    @ModifyArg(method = "start", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world" +
                    "/entity/ai/navigation" +
                    "/PathNavigation;moveTo" +
                    "(Lnet/minecraft/world" +
                    "/level/pathfinder/Path;" +
                    "D)Z"),
            index = 1)
    private double susu609$approachSpeedStart(
            double speed) {
        return susu609$approachSpeed(speed);
    }
}
