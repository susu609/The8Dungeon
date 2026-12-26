package net.susu609.the8dungeon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonClientState;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import org.jetbrains.annotations.Nullable;

/**
 * Player crosses a door threshold toward an
 * UNVISITED room: walk ~3 blocks inside
 * automatically,
 * movement keys are locked for that time.
 * The camera stays free; the path is steered
 * in world space.
 * Client only; the server waits until the
 * player is deep enough before closing the
 * doors (RoomEntry).
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class DoorAutoWalk {
    private static final double INSIDE = 3.0;
            // target: 3 blocks past the door
            // centre
    private static final int TIMEOUT = 60;
            // 3 s: if stuck, give control back
    private static Vec3 target;
    private static @Nullable Vec3 last;
            // position at the previous input
            // update
    private static int ticks, cooldown;
    private static LocalPlayer owner;
    private static DungeonLayout ownerLayout;

    private DoorAutoWalk() {
    }

    private static @Nullable Vec3 findTarget(
            Vec3 from, Vec3 to,
            DungeonLayout layout) {
        BlockPos o = DungeonBuilder.fixedOrigin(layout.params());
        for (DungeonLayout.Door d : layout.doors()) {
            int dir =
                    DungeonBuilder.doorWalkCrossing(d, o, from, to);
            if (dir == 0) continue;

            int ax = d.east() ?
                    d.cx() + (dir > 0 ? 1 : 0) :
                    d.cx();                //
            // cell AHEAD
            int az = d.east() ? d.cz() : d.cz() + (dir > 0 ? 1 : 0);
            DungeonLayout.Room ahead = layout.roomAt(ax, az);
            if (ahead == null || DungeonClientState.visited().contains(ahead.id()))
                return null;   // known room:
            // free movement
            Vec3 c =
                    DungeonBuilder.doorCenter(d,
                            o);
            return d.east() ?
                    new Vec3(c.x + dir * INSIDE,
                            to.y, c.z) :
                    new Vec3(c.x, to.y,
                            c.z + dir * INSIDE);
        }
        return null;
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        DungeonLayout layout = DungeonClientState.layout();
        if (event.getEntity() != p) return;
        if (!canWalk(p, layout)) {
            reset();
            return;
        }
        Vec3 now = p.position();
        Vec3 prev = track(p, layout, now);
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (target == null && prev != null)
            target = findTarget(prev, now,
                    layout);
        if (target == null) return;

        Vec3 to = target.subtract(now);
        if (Math.abs(to.y) > 2.0 ||
                to.horizontalDistance() < 0.4) {
            stop(0);   // fell or climbed
            // away, or arrived
        } else if (++ticks > TIMEOUT) {
            stop(100);
        } else {
            steer(event.getInput(), p.getYRot(),
                    to);
        }
    }

    private static boolean canWalk(
            @Nullable LocalPlayer p,
            @Nullable DungeonLayout layout) {
        return p != null && layout != null &&
                DungeonClientState.ready()
                && p.isAlive() &&
                !p.isSpectator() &&
                !p.isCreative()
                && !p.isPassenger() &&
                p.level().dimension() ==
                        Level.OVERWORLD;
    }

    /**
     * Remembers this position and returns the
     * previous one; null after a new player,
     * a new layout or a teleport.
     */
    private static @Nullable Vec3 track(
            LocalPlayer p, DungeonLayout layout,
            Vec3 now) {
        if (owner != p || ownerLayout != layout) {
            reset();
            owner = p;
            ownerLayout = layout;
        }
        Vec3 prev = last;
        if (prev != null && prev.distanceToSqr(now) > 4.0) {
            // A server teleport or discontinuous position must not start a walk.
            stop(0);
            prev = null;
        }
        last = now;
        return prev;
    }

    /**
     * World direction -> local impulses for the
     * CURRENT yaw (inverse of
     * Entity.getInputVector), so looking around
     * never bends the path. Locks the movement
     * keys.
     */
    private static void steer(Input in,
                              float yaw,
                              Vec3 to) {
        double len = to.horizontalDistance();
        double wx = to.x / len, wz = to.z / len;
        float s = Mth.sin(yaw * Mth.DEG_TO_RAD);
        float c = Mth.cos(yaw * Mth.DEG_TO_RAD);
        in.forwardImpulse =
                (float) (wz * c - wx * s);
        in.leftImpulse =
                (float) (wx * c + wz * s);
        in.up = in.down = in.left = in.right =
                in.jumping =
                        in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        DungeonClientState.apply(false, 0L);
    }

    @SubscribeEvent
    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    private static void reset() {
        stop(0);
        last = null;
        owner = null;
        ownerLayout = null;
    }

    private static void stop(int rest) {
        target = null;
        ticks = 0;
        cooldown = rest;
    }
}
