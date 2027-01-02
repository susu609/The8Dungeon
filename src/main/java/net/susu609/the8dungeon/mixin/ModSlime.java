package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import net.susu609.the8dungeon.dungeon.RoomClear;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Slime hooks.
 * - Pot slimes stay tiny yet hit for 1.
 * - Tiny room slimes hit for a little
 *   (vanilla: size 1 never hurts).
 * - One contact hit per second per slime.
 * - Contact damage gets the STR bonus once:
 *   slimes hurt through dealDamage, never
 *   through Mob.doHurtTarget (see ModMob).
 * - Room slimes: vanilla setSize must not
 *   undo the derived max health, and split
 *   children join the parent's room with
 *   fresh stats for their own size.
 */
@Mixin(Slime.class)
public abstract class ModSlime {

    /**
     * Ticks between two contact hits of one
     * slime. Vanilla touches every tick and
     * relied on hurt immunity, which
     * mob_attack now bypasses (see the
     * bypasses_cooldown damage type tag).
     */
    @Unique
    private static final int CONTACT_COOLDOWN =
            20;
    /**
     * Least damage of a tiny room slime: its
     * size and STR alone give only 0.1. Kept
     * low because one large slime can end as
     * up to 16 tiny ones, each with its own
     * cooldown.
     */
    @Unique
    private static final float
            TINY_ROOM_DAMAGE =
            0.5F;
    /**
     * Vanilla reach is 0.6 x size between
     * centers. For size 1 that is only 0.05
     * beyond the two hitboxes, and entities
     * push each other further apart than
     * that, so it would almost never hit.
     */
    @Unique
    private static final double
            VANILLA_TINY_REACH =
            0.6D;
    @Unique
    private static final double
            TINY_ROOM_REACH =
            0.9D;
    @Unique
    private long susu609$nextContactHit;

    @WrapOperation(method = "dealDamage",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft" +
                            "/world/entity" +
                            "/LivingEntity;" +
                            "hurt(Lnet/minecraft" +
                            "/world/damagesource" +
                            "/DamageSource;F)Z"))
    private boolean susu609$contactHit(
            LivingEntity target,
            DamageSource source, float amount,
            Operation<Boolean> original) {
        long now = target.level().getGameTime();
        if (now < susu609$nextContactHit)
            return false;
        boolean hurt = original.call(target,
                source, amount);
        if (hurt) susu609$nextContactHit =
                now + CONTACT_COOLDOWN;
        return hurt;
    }

    /**
     * Scales the distance, so vanilla's own
     * check uses TINY_ROOM_REACH.
     */
    @ModifyExpressionValue(
            method = "dealDamage",
            at = @At(value = "INVOKE",
                    target =
                            "Lnet/minecraft" +
                                    "/world" +
                                    "/entity" +
                                    "/monster" +
                                    "/Slime;" +
                                    "distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double susu609$tinyReach(
            double distanceSqr) {
        if (!susu609$isTinyRoomSlime())
            return distanceSqr;
        double scale = VANILLA_TINY_REACH /
                TINY_ROOM_REACH;
        return distanceSqr * scale * scale;
    }

    @Inject(method = "isDealsDamage",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$tinySlimeDealsDamage(
            CallbackInfoReturnable<Boolean> cir) {
        Slime slime = (Slime) (Object) this;
        boolean potSlime = slime.getTags()
                .contains(
                        DungeonPots.SLIME_TAG);
        if ((potSlime ||
                susu609$isTinyRoomSlime())
                && slime.isEffectiveAi())
            cir.setReturnValue(true);
    }

    @ModifyReturnValue(
            method = "getAttackDamage",
            at = @At("RETURN"))
    private float susu609$strDamage(
            float original) {
        float damage = (float) CombatDamage
                .calculateMelee(
                        (Slime) (Object) this,
                        original);
        return susu609$isTinyRoomSlime()
                ? Math.max(TINY_ROOM_DAMAGE,
                damage) : damage;
    }

    @Unique
    private boolean susu609$isTinyRoomSlime() {
        Slime slime = (Slime) (Object) this;
        return slime.isTiny() &&
                RoomTag.isRoomMob(slime);
    }

    /**
     * setSize resets MAX_HEALTH to size^2
     * (also on load). Put back the CON-based
     * value at once for room slimes.
     */
    @Inject(method = "setSize",
            at = @At("TAIL"))
    private void susu609$keepDerivedHealth(
            int size, boolean resetHealth,
            CallbackInfo ci) {
        Slime slime = (Slime) (Object) this;
        if (!slime.level().isClientSide() &&
                RoomTag.isRoomMob(slime))
            DerivedStatHandler
                    .updateMaxHealth(slime);
    }

    /**
     * Each split child: copy only the room
     * tag (so the room stays in COMBAT), then
     * stats for its own size. Modifiers,
     * effects and other bonuses of the parent
     * are never copied (vanilla creates a
     * fresh entity).
     */
    @WrapOperation(method = "remove",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft" +
                            "/world/level" +
                            "/Level;" +
                            "addFreshEntity" +
                            "(Lnet/minecraft" +
                            "/world/entity" +
                            "/Entity;)Z"))
    private boolean susu609$roomChild(
            Level level, Entity child,
            Operation<Boolean> original) {
        Slime parent = (Slime) (Object) this;
        Integer room = RoomTag.roomIdOf(parent);
        if (room != null &&
                child instanceof Slime slime) {
            slime.addTag(RoomTag.of(room));
            RoomMob.sizeSlime(slime,
                    slime.getSize());
        }
        return original.call(level, child);
    }
    @Inject(method = "remove", at = @At("TAIL"))
    private void susu609$afterSplit(Entity.RemovalReason reason, CallbackInfo ci) {
        Slime slime = (Slime) (Object) this;
        if (reason == Entity.RemovalReason.KILLED && slime.getSize() > 1
                && slime.isDeadOrDying() && slime.level() instanceof ServerLevel level) {
            RoomClear.tryClear(level, slime);
        }
    }
}
