package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonClientState;

/**
 * GameTests for the AutoWalk trigger
 * (DungeonBuilder.doorCrossing).
 * Run: sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class DoorCrossingGameTests {
    private static final BlockPos O =
            BlockPos.ZERO;
    private static final DungeonLayout.Door
            EAST =
            new DungeonLayout.Door(0, 1, 0, 0,
                    true);
    private static final DungeonLayout.Door
            SOUTH =
            new DungeonLayout.Door(0, 1, 0, 0,
                    false);

    /**
     * Checks a move given relative to the
     * door centre: (along, across).
     */
    private static void expect(GameTestHelper h,
                               DungeonLayout.Door d,
                               String name,
                               int want,
                               double a0,
                               double s0,
                               double a1,
                               double s1) {
        Vec3 c =
                DungeonBuilder.doorCenter(d, O);
        double x0 =
                d.east() ? c.x + a0 : c.x + s0,
                z0 = d.east() ? c.z + s0 :
                        c.z + a0;
        double x1 =
                d.east() ? c.x + a1 : c.x + s1,
                z1 = d.east() ? c.z + s1 :
                        c.z + a1;
        int got = DungeonBuilder.doorCrossing(d,
                O, x0, z0, x1, z1);
        if (got != want)
            h.fail(name + ": expected " + want +
                    ", got " + got);
    }

    @GameTest(batch = "door",
            template = "empty")
    public static void falseTriggers(
            GameTestHelper h) {
        for (DungeonLayout.Door d :
                new DungeonLayout.Door[]{
                EAST, SOUTH}) {
            expect(h, d,
                    "standing still in the " +
                            "door",
                    0, -0.1, 0, -0.1, 0);
            expect(h, d, "standing at the edge",
                    0, -0.9, 0.6, -0.9, 0.6);
            expect(h, d,
                    "walking past along the " +
                            "wall",
                    0, -1.2, -2, -1.2, 2);
            expect(h, d,
                    "walking across the " +
                            "doorway",
                    0, -0.05, -0.6, 0.05, 0.6);
            expect(h, d, "brushing the jamb", 0,
                    -0.1, 0.9, 0.1, 0.9);
            expect(h, d,
                    "approaching, not yet " +
                            "over the " +
                            "threshold",
                    0, -0.6, 0, -0.3, 0);
            expect(h, d,
                    "walking away from the " +
                            "door",
                    0, 0.3, 0, 0.6, 0);
        }
        h.succeed();
    }

    @GameTest(batch = "door",
            template = "empty")
    public static void realCrossings(
            GameTestHelper h) {
        for (DungeonLayout.Door d :
                new DungeonLayout.Door[]{
                EAST, SOUTH}) {
            expect(h, d,
                    "forward through the " +
                            "middle",
                    1, -0.1, 0, 0.1, 0.05);
            expect(h, d,
                    "backward through the " +
                            "middle",
                    -1, 0.1, 0.2, -0.1, 0.2);
            expect(h, d,
                    "diagonal but mostly along",
                    1, -0.15, -0.3, 0.15, -0.2);
        }
        h.succeed();
    }

    @GameTest(batch = "door", template = "empty")
    public static void walkCrossingRejectsDiscontinuities(GameTestHelper h) {
        for (DungeonLayout.Door d : new DungeonLayout.Door[]{EAST, SOUTH}) {
            Vec3 c = DungeonBuilder.doorCenter(d, O);
            Vec3 step = d.east() ? new Vec3(0.2, 0, 0) : new Vec3(0, 0, 0.2);
            Vec3 a = c.subtract(step), b = c.add(step);
            h.assertTrue(DungeonBuilder.doorWalkCrossing(d, O, a, b) == 1, "forward");
            h.assertTrue(DungeonBuilder.doorWalkCrossing(d, O, b, a) == -1, "reverse");
            h.assertTrue(DungeonBuilder.doorWalkCrossing(d, O,
                    c.subtract(step.scale(10)), c.add(step.scale(10))) == 0, "teleport");
            for (double y : new double[]{-1, 5}) {
                h.assertTrue(DungeonBuilder.doorWalkCrossing(d, O,
                        a.add(0, y, 0), b.add(0, y, 0)) == 0, "outside door height");
            }
        }
        h.succeed();
    }

    @GameTest(batch = "door", template = "empty")
    public static void snapshotReplacesVisited(GameTestHelper h) {
        try {
            DungeonClientState.apply(true, 123L);
            h.assertTrue(!DungeonClientState.ready() && DungeonClientState.visited().isEmpty(),
                    "seed alone must not enable AutoWalk");
            DungeonClientState.setVisited(123L, 1, new int[]{1, 2});
            var old = DungeonClientState.visited();
            h.assertTrue(DungeonClientState.ready() && old.contains(1), "snapshot missing");
            DungeonClientState.setVisited(123L, 1, new int[]{3});
            h.assertTrue(!DungeonClientState.visited().contains(1) && old.contains(1),
                    "snapshot not replaced");
            DungeonClientState.apply(true, 456L);
            h.assertTrue(!DungeonClientState.ready() && DungeonClientState.visited().isEmpty(),
                    "old layout state leaked");
            DungeonClientState.apply(false, 0L);
            DungeonClientState.setVisited(456L, 1, new int[]{4});
            h.assertTrue(DungeonClientState.layout() == null && !DungeonClientState.ready()
                    && DungeonClientState.visited().isEmpty(), "late snapshot after disconnect");
        } finally {
            DungeonClientState.apply(false, 0L);
        }
        h.succeed();
    }

    @GameTest(batch = "floor_state", template = "empty")
    public static void floorSnapshotRejectsStaleRooms(GameTestHelper h) {
        try {
            DungeonClientState.apply(true, 123L, 1);
            DungeonClientState.setVisited(123L, 1, new int[]{4});
            h.assertTrue(DungeonClientState.ready() && DungeonClientState.floor() == 1,
                    "Floor 1 snapshot missing");

            DungeonClientState.apply(true, 123L, 2);
            DungeonClientState.setVisited(123L, 1, new int[]{4});
            DungeonClientState.setVisited(999L, 2, new int[]{5});
            h.assertTrue(DungeonClientState.floor() == 2 && !DungeonClientState.ready()
                            && DungeonClientState.visited().isEmpty(),
                    "old floor or seed snapshot enabled AutoWalk");

            DungeonClientState.setVisited(123L, 2, new int[]{0});
            h.assertTrue(DungeonClientState.ready() && DungeonClientState.visited().contains(0)
                            && !DungeonClientState.visited().contains(4),
                    "current floor snapshot missing");
            DungeonClientState.apply(false, 0L, 0);
            DungeonClientState.setVisited(123L, 2, new int[]{0});
            h.assertTrue(DungeonClientState.floor() == 0 && DungeonClientState.layout() == null
                            && !DungeonClientState.ready(), "disconnect kept floor data");
        } finally {
            DungeonClientState.apply(false, 0L, 0);
        }
        h.succeed();
    }

    @GameTest(batch = "floor_state", template = "empty")
    public static void floorPacketRoundTrip(GameTestHelper h) {
        net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer());
        try {
            var seed = new net.susu609.the8dungeon.network.ClientboundDungeonSeedPacket(true, 123L, 2);
            net.susu609.the8dungeon.network.ClientboundDungeonSeedPacket.encode(seed, buf);
            var decoded = new net.susu609.the8dungeon.network.ClientboundDungeonSeedPacket(buf);
            h.assertTrue(decoded.present && decoded.seed == 123L && decoded.floor == 2
                            && buf.readableBytes() == 0, "seed packet lost floor");
            var rooms = new net.susu609.the8dungeon.network.ClientboundVisitedRoomsPacket(
                    123L, 2, new int[]{0, 4});
            net.susu609.the8dungeon.network.ClientboundVisitedRoomsPacket.encode(rooms, buf);
            var decodedRooms = new net.susu609.the8dungeon.network.ClientboundVisitedRoomsPacket(buf);
            h.assertTrue(decodedRooms.seed == 123L && decodedRooms.floor == 2
                            && java.util.Arrays.equals(decodedRooms.rooms, rooms.rooms)
                            && buf.readableBytes() == 0, "visited packet lost identity");
        } finally {
            buf.release();
        }
        h.succeed();
    }
}
