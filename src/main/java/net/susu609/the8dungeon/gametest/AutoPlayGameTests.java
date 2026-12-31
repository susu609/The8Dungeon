package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.autoplay.AutoPlay;
import net.susu609.the8dungeon.autoplay.BotProfile;
import net.susu609.the8dungeon.autoplay.RunReport;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;

import java.util.UUID;

/**
 * One real run in the normal suite. The autoPlay Gradle task plays many, see AutoPlayRuns.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class AutoPlayGameTests {
    private static final int RUNS = 1;
    private static final long SEED = 1L;

    /**
     * The run must end by itself (won or died), the old dungeon must come back, and a person online
     * watches meanwhile and gets the old game mode back.
     */
    @GameTest(template = "empty", batch = "auto_play", timeoutTicks = Integer.MAX_VALUE)
    public static void botFinishesRun(GameTestHelper h) {
        DungeonSavedData data = DungeonSavedData.get(h.getLevel());
        long oldSeed = data.seed();
        var server = h.getLevel().getServer();
        var person = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "watcher"));
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, person);
        person.setGameMode(GameType.SURVIVAL);
        h.assertTrue(AutoPlay.start(server, BotProfile.BASIC, RUNS, SEED), "already running");
        boolean[] watched = {false};
        h.startSequence()
                .thenWaitUntil(() -> {
                    watched[0] |= person.isSpectator() && person.getCamera() != person;
                    h.assertTrue(!AutoPlay.isRunning(), "still running");
                })
                .thenExecute(() -> {
                    boolean released = person.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                            && person.getCamera() == person;
                    server.getPlayerList().remove(person);
                    channel.finishAndReleaseAll();
                    h.assertTrue(watched[0], "the person must watch the bot");
                    h.assertTrue(released, "the person must get control back");
                    checkResult(h, data, oldSeed);
                })
                .thenSucceed();
    }

    private static void checkResult(GameTestHelper h, DungeonSavedData data, long oldSeed) {
        var outcomes = AutoPlay.lastOutcomes();
        h.assertTrue(outcomes.values().stream().mapToInt(Integer::intValue).sum() == RUNS, "runs missing");
        h.assertTrue(!outcomes.containsKey(RunReport.Outcome.TIMEOUT), "bot got stuck: " + outcomes);
        h.assertTrue(data.seed() == oldSeed && !data.runOver(), "old dungeon not given back");
    }
}
