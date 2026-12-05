package net.susu609.the8dungeon.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enderman trong dungeon: quay về hướng đích
 * và đợi 10 tick rồi mới teleport.
 */
@Mixin(EnderMan.class)
public abstract class ModEnderMan {
    @Unique
    private static final int TELEPORT_DELAY =
            10;
    @Unique
    private Vec3 susu609$teleportTarget;
    @Unique
    private long susu609$teleportTime;
    @Unique
    private float susu609$teleportYaw;
    @Unique
    private boolean susu609$executingTeleport;

    @Shadow
    protected abstract boolean teleport(
            double x, double y, double z);

    @ModifyExpressionValue(
            method = "teleport(DDD)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet" +
                            "/minecraftforge" +
                            "/event" +
                            "/ForgeEventFactory;onEnderTeleport(Lnet/minecraft/world/entity/LivingEntity;DDD)Lnet/minecraftforge/event/entity/EntityTeleportEvent$EnderEntity;",
                    remap = false
            )
    )
    private EntityTeleportEvent.EnderEntity susu609$delayTeleport(
            EntityTeleportEvent.EnderEntity event) {
        EnderMan mob = (EnderMan) (Object) this;
        if (mob.level().isClientSide ||
                !RoomTag.isRoomMob(mob)
                || event.isCanceled() ||
                susu609$executingTeleport) {
            return event;
        }
        if (susu609$teleportTarget ==
                null) {   // chỉ nhận yêu cầu
            // đầu tiên
            susu609$teleportTarget =
                    new Vec3(event.getTargetX(),
                            event.getTargetY(),
                            event.getTargetZ());
            susu609$teleportTime =
                    mob.level().getGameTime() +
                            TELEPORT_DELAY;
            susu609$teleportYaw =
                    mob.getYHeadRot();
        }
        event.setCanceled(true);
        return event;
    }

    @Unique
    private void susu609$lookAtTeleportTarget(
            EnderMan mob) {
        double dx = susu609$teleportTarget.x -
                mob.getX();
        double dz = susu609$teleportTarget.z -
                mob.getZ();
        float targetYaw =
                (float) Math.toDegrees(
                        Mth.atan2(dz, dx)) -
                        90.0F;
        susu609$teleportYaw =
                Mth.approachDegrees(
                        susu609$teleportYaw,
                        targetYaw, 45.0F);
        mob.setYRot(susu609$teleportYaw);
        mob.setYHeadRot(susu609$teleportYaw);
        mob.setYBodyRot(susu609$teleportYaw);
        mob.setXRot(0.0F);
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void susu609$tickTeleport(
            CallbackInfo ci) {
        EnderMan mob = (EnderMan) (Object) this;
        if (mob.level().isClientSide ||
                susu609$teleportTarget == null)
            return;
        if (!mob.isAlive() ||
                !RoomTag.isRoomMob(mob)) {
            susu609$teleportTarget = null;
            return;
        }
        mob.getNavigation().stop();
        susu609$lookAtTeleportTarget(mob);
        if (mob.level().getGameTime() <
                susu609$teleportTime) return;

        Vec3 target = susu609$teleportTarget;
        susu609$teleportTarget = null;
        susu609$executingTeleport = true;
        try {
            teleport(target.x, target.y,
                    target.z);
        } finally {
            susu609$executingTeleport = false;
        }
    }
}
