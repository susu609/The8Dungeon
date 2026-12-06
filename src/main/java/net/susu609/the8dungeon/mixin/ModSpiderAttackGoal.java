package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.PathfinderMob;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla spiders drop their target at
 * random in bright light. Dungeon rooms are
 * torch-lit, so room spiders treat the light
 * as dark and keep chasing the player.
 */
@Mixin(targets = "net.minecraft.world.entity" +
        ".monster.Spider$SpiderAttackGoal")
public abstract class ModSpiderAttackGoal {

    @WrapOperation(method = "canContinueToUse",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft" +
                            "/world/entity" +
                            "/PathfinderMob;" +
                            "getLightLevelDependentMagicValue()F"))
    private float susu609$roomIgnoresLight(
            PathfinderMob mob,
            Operation<Float> original) {
        return RoomTag.isRoomMob(mob) ? 0F
                : original.call(mob);
    }
}
