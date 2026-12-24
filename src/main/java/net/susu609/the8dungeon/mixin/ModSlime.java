package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.susu609.the8dungeon.dungeon.RoomClear;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Slime hooks.
 * - Pot slimes stay tiny yet hit for 1.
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

    @Inject(method = "isDealsDamage",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$potSlimeDealsDamage(
            CallbackInfoReturnable<Boolean> cir) {
        Slime slime = (Slime) (Object) this;
        if (slime.getTags().contains(
                DungeonPots.SLIME_TAG) &&
                slime.isEffectiveAi())
            cir.setReturnValue(true);
    }

    @ModifyReturnValue(
            method = "getAttackDamage",
            at = @At("RETURN"))
    private float susu609$strDamage(
            float original) {
        return (float) CombatDamage
                .calculateMelee(
                        (Slime) (Object) this,
                        original);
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
