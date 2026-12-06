package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;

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
}
