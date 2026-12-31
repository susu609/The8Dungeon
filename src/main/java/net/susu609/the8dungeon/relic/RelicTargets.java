package net.susu609.the8dungeon.relic;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.world.entity.TargetDummyEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Who a Relic may hit: monsters, room mobs and the target dummy, never players or the merchant. */
public final class RelicTargets {
    /** Extra width around hitboxes, so aiming is forgiving. */
    private static final float AIM_MARGIN = 0.3F;

    private RelicTargets() {
    }

    /** Mobs of a room nobody entered yet are invulnerable, so they do not count. */
    static boolean isEnemy(Entity entity) {
        return entity instanceof Mob mob && mob.isAlive() && !mob.isInvulnerable()
                && (mob instanceof Enemy || mob instanceof TargetDummyEntity || RoomTag.isRoomMob(mob));
    }

    public static List<Mob> around(
            Player player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        return player.level().getEntitiesOfClass(Mob.class, box,
                mob -> isEnemy(mob) && mob.distanceTo(player) <= radius);
    }

    /**
     * What the player aims at: end is the
     * enemy, the block in the way or the
     * full range. face: of that block.
     */
    public record Aim(@Nullable Mob enemy,
                      Vec3 end,
                      @Nullable Direction face) {
    }

    /** enemy is null when there is none before the first block. */
    static Aim aim(Player player,
                   double range) {
        return aim(player,
                player.getEyePosition(),
                player.getLookAngle(), range);
    }

    /**
     * The client passes the eye and look of
     * the frame it draws.
     */
    public static Aim aim(Player player,
                          Vec3 eye, Vec3 look,
                          double range) {
        Vec3 far = eye.add(look.scale(range));
        BlockHitResult block = player.level()
                .clip(new ClipContext(eye, far,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        player));
        Vec3 end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end,
                new AABB(eye, end).inflate(1), RelicTargets::isEnemy,
                AIM_MARGIN);
        if (hit != null) return new Aim(
                (Mob) hit.getEntity(),
                middle(hit.getEntity()), null);
        return new Aim(null, end,
                block.getType() ==
                        HitResult.Type.BLOCK ?
                        block.getDirection() :
                        null);
    }

    /**
     * About where the item in this hand is
     * seen, to start a line there and keep
     * the crosshair clear.
     */
    public static Vec3 hand(Player player,
                            Vec3 eye, Vec3 look,
                            InteractionHand hand) {
        boolean right = (player.getMainArm() ==
                HumanoidArm.RIGHT) == (hand ==
                InteractionHand.MAIN_HAND);
        Vec3 side =
                Vec3.directionFromRotation(0,
                        player.getYRot() +
                                (right ? 90 :
                                        -90));
        return eye.add(look.scale(0.7))
                .add(side.scale(0.35)).add(0,
                        -0.25, 0);
    }

    static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    /** Attribute value, 0 when the entity does not have it. */
    static double stat(LivingEntity entity, Attribute attribute) {
        return entity.getAttribute(attribute) == null ? 0 : entity.getAttributeValue(attribute);
    }
}
