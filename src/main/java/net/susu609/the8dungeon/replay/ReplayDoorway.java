package net.susu609.the8dungeon.replay;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

/**
 * Takes the camera behind the player through
 * the middle of a door, close to the player.
 * The gate falls while the camera is still
 * on its way, so it is not drawn around the
 * camera.
 */
final class ReplayDoorway {
    private static final double APPROACH = 4;
    /**
     * From here to the gate the camera is
     * fully lined up.
     */
    private static final double LINED_UP = 1;
    /**
     * As far as DoorAutoWalk takes the player.
     */
    private static final double INSIDE = 3;
    private static final double MAX_SIDE = 2.5;
    /**
     * How far the camera may leave the
     * player to get to the middle of the door.
     */
    private static final double MAX_SHIFT = 0.7;
    /**
     * Half the size of a gate and a little
     * more: the camera must not see it from
     * inside.
     */
    private static final double GATE_DEPTH =
            0.65;
    private static final double GATE_WIDTH =
            1.15;
    private static final double WALK_SPEED =
            0.05;   // blocks per tick
    private static final double LAG = 0.15;
            // seconds

    private GateEntity gate;
    /**
     * The way the player walks through,
     * along the axis of the gate.
     */
    private Vec3 way = Vec3.ZERO;
    private double weight;

    static boolean isInGate(Vec3 camera,
                            GateEntity gate) {
        Vec3 axis =
                Vec3.directionFromRotation(0,
                        gate.getYRot());
        Vec3 offset = camera.subtract(
                gate.position());
        return Math.abs(offset.dot(axis)) <
                GATE_DEPTH
                && Math.abs(
                offset.dot(sideways(axis))) <
                GATE_WIDTH;
    }

    private static Vec3 sideways(Vec3 axis) {
        return new Vec3(-axis.z, 0, axis.x);
    }

    private static Vec3 velocity(
            Player player) {
        return new Vec3(
                player.getX() - player.xo, 0,
                player.getZ() - player.zo);
    }

    /**
     * Forgets the door, after a jump in time.
     */
    void reset() {
        gate = null;
        weight = 0;
    }

    void onFrame(Player player, Vec3 pivot,
                 double seconds) {
        if (gate != null)
            keepOrLeave(player, pivot);
        if (gate == null) find(player, pivot);
        double target = gate == null ? 0
                : Mth.clamp(
                (APPROACH + along(pivot)) /
                        (APPROACH - LINED_UP),
                0, 1);
        weight += (target - weight) *
                (1 - Math.exp(-seconds / LAG));
    }

    /**
     * 0 away from doors, 1 while the camera
     * is led through one.
     */
    double weight() {
        return weight;
    }

    float yaw() {
        return (float) (
                Mth.atan2(way.z, way.x) *
                        Mth.RAD_TO_DEG) - 90F;
    }

    /**
     * Moves the camera sideways, to the
     * middle of the door.
     */
    Vec3 shift(Vec3 pivot) {
        if (gate == null) return Vec3.ZERO;
        double side = Mth.clamp(side(pivot),
                -MAX_SHIFT, MAX_SHIFT);
        return sideways(way).scale(
                -side * weight);
    }

    private void keepOrLeave(Player player,
                             Vec3 pivot) {
        double speed =
                velocity(player).dot(way);
        if (gate.isRemoved() ||
                speed < -WALK_SPEED ||
                along(pivot) >= INSIDE
                || along(pivot) < -APPROACH ||
                Math.abs(side(pivot)) >
                        MAX_SIDE) gate = null;
    }

    /**
     * Gates are shut during a fight, so
     * fighting next to one does not move the
     * camera.
     */
    private void find(Player player,
                      Vec3 pivot) {
        for (GateEntity near : player.level()
                .getEntitiesOfClass(
                        GateEntity.class,
                        player.getBoundingBox()
                                .inflate(
                                        APPROACH +
                                                1),
                        GateEntity::isOpen)) {
            if (isWalkingThrough(near, player,
                    pivot)) return;
        }
        gate = null;
    }

    private boolean isWalkingThrough(
            GateEntity near, Player player,
            Vec3 pivot) {
        Vec3 axis =
                Vec3.directionFromRotation(0,
                        near.getYRot());
        Vec3 velocity = velocity(player);
        gate = near;
        way = velocity.dot(axis) < 0 ?
                axis.reverse() : axis;
        return velocity.dot(way) > WALK_SPEED
                &&
                player.getLookAngle().dot(way) >
                        0
                && along(pivot) > -APPROACH &&
                along(pivot) < INSIDE - LINED_UP
                && Math.abs(side(pivot)) <
                MAX_SIDE;
    }

    /**
     * Blocks past the gate, negative in
     * front of it.
     */
    private double along(Vec3 pivot) {
        return pivot.subtract(gate.position())
                .dot(way);
    }

    private double side(Vec3 pivot) {
        return pivot.subtract(gate.position())
                .dot(sideways(way));
    }
}
