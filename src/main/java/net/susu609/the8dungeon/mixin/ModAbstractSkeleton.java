package net.susu609.the8dungeon.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.dungeon.DungeonArcherGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dungeon archers (DungeonArcherGoal.KEY)
 * pick exactly one combat goal: the dungeon
 * bow goal while they have a bow and arrows,
 * otherwise a slower melee goal. Vanilla's
 * bowGoal/meleeGoal are always removed for
 * them, so ranged and melee never compete.
 * Unmarked skeletons run vanilla code.
 */
@Mixin(AbstractSkeleton.class)
public abstract class ModAbstractSkeleton
        extends Monster {

    /**
     * Out of arrows: slower than vanilla 1.2.
     */
    @Unique
    private static final double
            susu609$MELEE_SPEED = 1.0D;

    @Shadow
    @Final
    private RangedBowAttackGoal<AbstractSkeleton>
            bowGoal;
    @Shadow
    @Final
    private MeleeAttackGoal meleeGoal;

    @Unique
    private DungeonArcherGoal susu609$bow;
    @Unique
    private MeleeAttackGoal susu609$melee;

    protected ModAbstractSkeleton(
            EntityType<? extends Monster> t,
            Level l) {
        super(t, l);
    }

    @Inject(method = "reassessWeaponGoal",
            at = @At("HEAD"),
            cancellable = true)
    private void susu609$dungeonGoals(
            CallbackInfo ci) {
        if (!DungeonArcherGoal.isArcher(this))
            return;
        ci.cancel();
        if (level() == null ||
                level().isClientSide()) return;
        AbstractSkeleton self =
                (AbstractSkeleton) (Object) this;
        if (susu609$bow == null) {
            susu609$bow =
                    new DungeonArcherGoal(self);
            susu609$melee = new MeleeAttackGoal(
                    self, susu609$MELEE_SPEED,
                    false);
        }
        goalSelector.removeGoal(bowGoal);
        goalSelector.removeGoal(meleeGoal);
        goalSelector.removeGoal(susu609$bow);
        goalSelector.removeGoal(susu609$melee);
        goalSelector.addGoal(4,
                DungeonArcherGoal.canShoot(this)
                        ? susu609$bow
                        : susu609$melee);
    }
}
