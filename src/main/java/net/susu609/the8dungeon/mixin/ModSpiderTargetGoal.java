package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Mob;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla spiders only pick a player (or
 * golem) target in the dark. Room spiders
 * pick one in any light; the player goal
 * already outranks the golem goal.
 */
@Mixin(targets = "net.minecraft.world.entity" +
        ".monster.Spider$SpiderTargetGoal")
public abstract class ModSpiderTargetGoal {

    @WrapOperation(method = "canUse",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft" +
                            "/world/entity" +
                            "/Mob;" +
                            "getLightLevelDependentMagicValue()F"))
    private float susu609$roomIgnoresLight(
            Mob mob,
            Operation<Float> original) {
        return RoomTag.isRoomMob(mob) ? 0F
                : original.call(mob);
    }
}
