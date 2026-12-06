package net.susu609.the8dungeon.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Spider;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla spiders climb whenever they touch
 * a wall, so in a room they run up the wall
 * and sit near the ceiling. Room spiders
 * (both sizes) only climb while their target
 * is above them; otherwise they drop back
 * down and keep chasing.
 */
@Mixin(Spider.class)
public abstract class ModSpider {

    /**
     * Target must be this much higher.
     */
    private static final double CLIMB_MIN_DY =
            0.5D;

    @Inject(method = "tick", at = @At("TAIL"))
    private void susu609$climbOnlyUp(
            CallbackInfo ci) {
        Spider spider = (Spider) (Object) this;
        if (spider.level().isClientSide() ||
                !spider.isClimbing() ||
                !RoomTag.isRoomMob(spider))
            return;
        LivingEntity target =
                spider.getTarget();
        if (target == null ||
                target.getY() < spider.getY()
                        + CLIMB_MIN_DY)
            spider.setClimbing(false);
    }
}
