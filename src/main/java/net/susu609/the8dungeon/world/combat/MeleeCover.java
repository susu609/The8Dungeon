package net.susu609.the8dungeon.world.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonClientState;

/**
 * Melee cannot reach over the 1.5 block room obstacles.
 * <p>
 * Eyes are at 1.62, so the vanilla crosshair ray passes over such a wall and hits the head behind it.
 * The rule here ignores height: a level line just below the wall top must be free between both fighters.
 * Lower things (pots, slabs) never block, and arrows and sight are not affected.
 */
public final class MeleeCover {

    /** Above a 1 block pot, below the 1.5 block obstacle. */
    private static final double LINE_HEIGHT = 1.25;

    private MeleeCover() {
    }

    /** True if a wall stands between the attacker and the point it aims at on the target. */
    public static boolean blocks(LivingEntity attacker, LivingEntity target) {
        // The lower fighter gives the floor, so jumping does not lift the line over the wall.
        double y = Math.min(attacker.getY(), target.getY()) + LINE_HEIGHT;
        Vec3 aim = aimPoint(attacker, target);
        Vec3 from = new Vec3(attacker.getX(), y, attacker.getZ());
        Vec3 to = new Vec3(aim.x, y, aim.z);
        // Standing on the wall, either of them can be hit freely.
        if (isOnTop(attacker, from) || isOnTop(target, new Vec3(target.getX(), y, target.getZ()))) return false;
        return attacker.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, attacker)).getType() != HitResult.Type.MISS;
    }

    // Players hit where they look, so a target half visible beside a wall stays hittable. Mobs do not aim.
    private static Vec3 aimPoint(LivingEntity attacker, LivingEntity target) {
        if (!(attacker instanceof Player player)) return target.position();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1F).scale(player.getEntityReach()));
        return target.getBoundingBox().clip(eye, end).orElse(target.position());
    }

    private static boolean isOnTop(LivingEntity entity, Vec3 line) {
        if (entity.onGround() && entity.getY() > line.y) return true;
        // In the air above the wall: the line starts inside it.
        return entity.level().getBlockCollisions(null, new AABB(line, line).inflate(0.001)).iterator().hasNext();
    }

    /** Stops the click before the attack packet, so a blocked hit costs no cooldown; the hand still swings. */
    @Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void onAttackKey(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft mc = Minecraft.getInstance();
            if (!event.isAttack() || mc.player == null || DungeonClientState.layout() == null) return;
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target
                    && blocks(mc.player, target)) {
                event.setCanceled(true);
            }
        }
    }
}
