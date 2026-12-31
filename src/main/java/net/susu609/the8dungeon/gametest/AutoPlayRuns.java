package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.autoplay.AutoPlay;
import net.susu609.the8dungeon.autoplay.BotProfile;

/**
 * Entry point of the autoPlay Gradle task. It is a GameTest only because that server needs no
 * client and does not wait for 20 ticks per second. The own namespace keeps it out of
 * runGameTestServer. It measures, so a lost or stuck run is a result and not a failure.
 */
@GameTestHolder("susu609_autoplay")
@PrefixGameTestTemplate(false)
public class AutoPlayRuns {
    private static final int RUNS = Integer.getInteger("susu609.autoplay.runs", 5);
    private static final long SEED = Long.getLong("susu609.autoplay.seed", 1L);

    @GameTest(template = "empty", timeoutTicks = Integer.MAX_VALUE)
    public static void play(GameTestHelper h) {
        h.assertTrue(AutoPlay.start(h.getLevel().getServer(), BotProfile.BASIC, RUNS, SEED), "already running");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!AutoPlay.isRunning(), "still running"))
                .thenSucceed();
    }
}
