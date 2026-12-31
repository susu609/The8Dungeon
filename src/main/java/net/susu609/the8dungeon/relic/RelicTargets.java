package net.susu609.the8dungeon.relic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.world.entity.TargetDummyEntity;

import java.util.List;

/** Who a Relic may hit: monsters, room mobs and the target dummy, never players or the merchant. */
final class RelicTargets {
    /** Extra width around hitboxes, so aiming is forgiving. */
    private static final float AIM_MARGIN = 0.3F;

    private RelicTargets() {
    }

    /** Mobs of a room nobody entered yet are invulnerable, so they do not count. */
    static boolean isEnemy(Entity entity) {
        return entity instanceof Mob mob && mob.isAlive() && !mob.isInvulnerable()
                && (mob instanceof Enemy || mob instanceof TargetDummyEntity || RoomTag.isRoomMob(mob));
    }

    static List<Mob> around(ServerPlayer player, double radius) {
        AABB box = player.getBoundingBox().inflate(radius);
        return player.level().getEntitiesOfClass(Mob.class, box,
                mob -> isEnemy(mob) && mob.distanceTo(player) <= radius);
    }

    /** What the player aims at: end is the enemy, the block in the way or the full range. */
    record Aim(Mob enemy, Vec3 end) {
    }

    /** enemy is null when there is none before the first block. */
    static Aim aim(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 far = eye.add(player.getLookAngle().scale(range));
        Vec3 end = player.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end,
                new AABB(eye, end).inflate(1), RelicTargets::isEnemy, AIM_MARGIN);
        if (hit == null) return new Aim(null, end);
        return new Aim((Mob) hit.getEntity(), middle(hit.getEntity()));
    }

    static Vec3 middle(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    /** Attribute value, 0 when the entity does not have it. */
    static double stat(LivingEntity entity, Attribute attribute) {
        return entity.getAttribute(attribute) == null ? 0 : entity.getAttributeValue(attribute);
    }
}
