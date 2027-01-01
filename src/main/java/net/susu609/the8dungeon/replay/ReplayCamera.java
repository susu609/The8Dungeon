package net.susu609.the8dungeon.replay;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

/**
 * Where a replay is watched from. BEHIND
 * follows the back of the player who recorded.
 */
final class ReplayCamera {
    private static final double DISTANCE = 3.2;
    /**
     * Short enough to be past the gate
     * before it shuts.
     */
    private static final double DOOR_DISTANCE =
            1.8;
    private static final double PIVOT_HEIGHT =
            1.75;
    private static final float PITCH = 14F;
    /**
     * Farther than this in one frame is a
     * jump in time, not a walk.
     */
    private static final double SNAP_DISTANCE =
            6;
    /**
     * Seconds each part takes to catch up:
     * the smaller, the stiffer.
     */
    private static final double MOVE_LAG = 0.07;
    private static final double TURN_LAG = 0.40;
    private static final double DOOR_TURN_LAG =
            0.15;
    private static final double BACK_OFF_LAG =
            0.50;
    private static final double
            MAX_FRAME_SECONDS = 0.1;
    /**
     * Half the size of the box that must fit
     * between player and camera.
     */
    private static final double MARGIN = 0.15;
    private static final double WALL_GAP = 0.1;
    private static final double MIN_DISTANCE =
            0.05;
    private static final double
            HIDE_PLAYER_DISTANCE = 0.8;
    private static final ReplayDoorway DOORWAY =
            new ReplayDoorway();
    private static Mode mode = Mode.BEHIND;
    private static Vec3 pivot;
    private static Vec3 place = Vec3.ZERO;
    private static float yaw;
    private static double distance;
    private static long lastFrame;
    private ReplayCamera() {
    }

    /**
     * Replay Mod changes it too: sneaking
     * frees the camera, a click on a player
     * looks through their eyes.
     */
    static Mode mode() {
        if (mode == Mode.EYES &&
                ReplayModBridge.isFreeCamera())
            mode = Mode.FREE;
        if (mode == Mode.FREE &&
                !ReplayModBridge.isFreeCamera())
            mode = Mode.EYES;
        return mode;
    }

    static void set(Mode value) {
        mode = value;
        pivot = null;
        if (value != Mode.EYES ||
                !ReplayModBridge.lookThroughPlayer())
            ReplayModBridge.freeCamera();
    }

    static void next() {
        Mode[] all = Mode.values();
        set(all[(mode().ordinal() + 1) %
                all.length]);
    }

    /**
     * True while a wall pushes the camera
     * into the head of the player.
     */
    static boolean isInsidePlayer(
            Player player) {
        return pivot != null &&
                distance < HIDE_PLAYER_DISTANCE
                && player ==
                ReplayModBridge.recordedPlayer();
    }

    static boolean isInGate(GateEntity gate) {
        return pivot != null &&
                ReplayDoorway.isInGate(place,
                        gate);
    }

    static void onFrame(float partialTick) {
        double seconds =
                secondsSinceLastFrame();
        if (mode != Mode.BEHIND) return;
        Player player =
                ReplayModBridge.recordedPlayer();
        if (player == null) return;
        if (!ReplayModBridge.isFreeCamera())
            ReplayModBridge.freeCamera();
        // a click on a player
        follow(player, partialTick, seconds);
        Vec3 from =
                pivot.add(DOORWAY.shift(pivot));
        Vec3 back = Vec3.directionFromRotation(
                PITCH, yaw).reverse();
        double free =
                freeDistance(player, from, back,
                        Mth.lerp(
                                DOORWAY.weight(),
                                DISTANCE,
                                DOOR_DISTANCE));
        // In at once, or the camera would be
        // in the wall; out slowly.
        distance = free < distance ? free :
                distance + (free - distance) *
                        part(seconds,
                                BACK_OFF_LAG);
        place = from.add(back.scale(distance));
        ReplayModBridge.placeCamera(place, yaw,
                PITCH);
    }

    /**
     * In replay time, so slow motion is
     * smooth too. Paused, a jump must still
     * arrive: real time.
     */
    private static double secondsSinceLastFrame() {
        long now = System.nanoTime();
        double seconds =
                Math.min(MAX_FRAME_SECONDS,
                        (now - lastFrame) /
                                1e9);
        lastFrame = now;
        return ReplayModBridge.isPaused() ?
                seconds : seconds *
                ReplayModBridge.speed();
    }

    private static void follow(Player player,
                               float partialTick,
                               double seconds) {
        Vec3 target =
                player.getPosition(partialTick)
                        .add(0, PIVOT_HEIGHT,
                                0);
        float look =
                player.getViewYRot(partialTick);
        if (pivot == null ||
                pivot.distanceTo(target) >
                        SNAP_DISTANCE) {
            pivot = target;
            yaw = look;
            distance = DISTANCE;
            DOORWAY.reset();
        }
        pivot = pivot.lerp(target,
                part(seconds, MOVE_LAG));
        DOORWAY.onFrame(player, pivot, seconds);
        double door = DOORWAY.weight();
        float aim =
                Mth.rotLerp((float) door, look,
                        DOORWAY.yaw());
        yaw += Mth.wrapDegrees(aim - yaw) *
                (float) part(seconds,
                        Mth.lerp(door, TURN_LAG,
                                DOOR_TURN_LAG));
    }

    private static double part(double seconds,
                               double lag) {
        return 1 - Math.exp(-seconds / lag);
    }

    /**
     * How far back the camera can go: a ray
     * from each corner of a small box, as
     * vanilla does.
     */
    private static double freeDistance(
            Player player, Vec3 start,
            Vec3 back, double wanted) {
        double free = wanted;
        for (int corner = 0; corner < 8;
             corner++) {
            Vec3 from = start.add(
                    (corner & 1) == 0 ? MARGIN :
                            -MARGIN,
                    (corner & 2) == 0 ? MARGIN :
                            -MARGIN,
                    (corner & 4) == 0 ? MARGIN :
                            -MARGIN);
            HitResult hit = player.level()
                    .clip(new ClipContext(from,
                            from.add(back.scale(
                                    wanted)),
                            ClipContext.Block.VISUAL,
                            ClipContext.Fluid.NONE,
                            player));
            if (hit.getType() !=
                    HitResult.Type.MISS)
                free = Math.min(free,
                        hit.getLocation()
                                .distanceTo(
                                        from) -
                                WALL_GAP);
        }
        return Math.max(MIN_DISTANCE, free);
    }

    enum Mode {BEHIND, EYES, FREE}
}
