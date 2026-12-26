package net.susu609.the8dungeon.mixin;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * attacks. Here the mob steps slowly after
 * the target during windup (telegraphed by
 * particles) and stands still in recovery.
 * The strike reaches a bit further than the
 * distance that starts it: walking away at
 * once dodges, staying to trade blows (see
 * AttackSlow) gets hit.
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
    /**
     * Blocks the strike reaches beyond the
     * distance that starts the windup.
     */
    @Unique
    private static final double HIT_MARGIN =
            0.5D;
    /**
     * Movement speed value while stepping in,
     * the same for every mob: about 0.09
     * blocks/tick (a walking player does
     * 0.22), so a fast mob is no harder to
     * walk away from.
     */
    @Unique
    private static final double STEP_SPEED =
            0.2D;
    /**
     * Gap between hitboxes where the mob stops
     * stepping, so it does not push.
     */
    @Unique
    private static final double STEP_GAP =
            0.2D;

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

    /**
     * Walks slowly at the target during windup.
     * Speed boosts (e.g. an angry Enderman)
     * are cancelled out, Slowness still counts.
     */
    @Unique
    private void susu609$stepIn(
            LivingEntity target) {
        double speed = Math.max(
                mob.getAttributeBaseValue(
                        Attributes.MOVEMENT_SPEED),
                mob.getAttributeValue(
                        Attributes.MOVEMENT_SPEED));
        double near = (mob.getBbWidth()
                + target.getBbWidth()) / 2.0D
                + STEP_GAP;
        double dx = target.getX() - mob.getX();
        double dz = target.getZ() - mob.getZ();
        if (speed <= 0.0D
                || dx * dx + dz * dz
                <= near * near
                || MeleeCover.blocks(mob,
                target)) {
            susu609$hold();
            return;
        }
        mob.getNavigation().stop();
        // Own height: never jump at the target.
        mob.getMoveControl().setWantedPosition(
                target.getX(), mob.getY(),
                target.getZ(),
                STEP_SPEED / speed);
    }

    @Unique
    private boolean susu609$canHit(
            LivingEntity target) {
        double reach = Math.sqrt(
                getAttackReachSqr(target))
                + HIT_MARGIN;
        return mob.getPerceivedTargetDistanceSquareForMeleeAttack(
                target) <= reach * reach
                && !MeleeCover.blocks(mob,
                target);
    }

    @Inject(method = "tick", at = @At("HEAD"),
            cancellable = true)
    private void susu609$phaseTick(
            CallbackInfo ci) {
        if (susu609$windup <= 0
                && susu609$recovery <= 0)
            return;
        ci.cancel();
        // Vanilla tick is skipped, so keep the
        // cooldown running: recovery
        // overlaps it.
        ticksUntilNextAttack = Math.max(0,
                ticksUntilNextAttack - 1);
        LivingEntity target = mob.getTarget();
        if (susu609$windup > 0) {
            if (target != null) {
                mob.getLookControl().setLookAt(
                        target, 30.0F, 30.0F);
                susu609$stepIn(target);
            } else {
                susu609$hold();
            }
            if (--susu609$windup > 0) return;
            susu609$hold();
            susu609$strike(target);
            return;
        }
        susu609$hold();
        susu609$recovery--;
    }

    /**
     * Swings at the end of windup; hits only
     * if the target is still in reach (plus
     * HIT_MARGIN). The
     * cooldown starts here, so recovery runs
     * inside it.
     */
    @Unique
    private void susu609$strike(
            LivingEntity target) {
        mob.swing(InteractionHand.MAIN_HAND);
        if (target != null && target.isAlive()
                && susu609$canHit(target))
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
     * recovery runs. Both stop navigation,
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
