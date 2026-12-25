package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;
import net.susu609.the8dungeon.dungeon.RunEnd;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Run over flag: set by the last death, saved, cleared by a new dungeon.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class RunEndGameTests {

    @GameTest(template = "empty", batch = "run_end")
    public static void runOverIsSavedAndReset(GameTestHelper h) {
        DungeonSavedData data = new DungeonSavedData();
        data.set(42L, 2);
        h.assertTrue(!data.runOver(), "a new run must not be over");
        data.setDirty(false);
        data.endRun();
        h.assertTrue(data.runOver() && data.isDirty(), "endRun must set the flag and mark it for saving");

        CompoundTag tag = data.save(new CompoundTag());
        h.assertTrue(DungeonSavedData.load(tag).runOver(), "flag lost after reload");
        tag.remove("run_over");
        h.assertTrue(!DungeonSavedData.load(tag).runOver(), "older saves must stay playable");

        data.set(43L);
        h.assertTrue(!data.runOver(), "a new dungeon must start a new run");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "run_end")
    public static void onlyLivingParticipantsKeepRun(GameTestHelper h) {
        List<ServerPlayer> party = new ArrayList<>();
        try {
            ServerPlayer dead = join(h, party);
            ServerPlayer mate = join(h, party);
            DungeonSavedData data = new DungeonSavedData();
            h.assertTrue(!RunEnd.endsRun(data, dead, List.of(dead)), "no dungeon, no run to end");
            data.set(42L);
            h.assertTrue(RunEnd.endsRun(data, dead, List.of(dead)), "solo death must end the run");
            h.assertTrue(!RunEnd.endsRun(data, dead, party), "a living teammate must keep the run");
            mate.setGameMode(GameType.SPECTATOR);
            h.assertTrue(RunEnd.endsRun(data, dead, party), "a spectator must not keep the run");
            mate.setGameMode(GameType.CREATIVE);
            h.assertTrue(RunEnd.endsRun(data, dead, party), "a creative player must not keep the run");
            h.assertTrue(!RunEnd.endsRun(data, mate, List.of(mate)), "a creative death must not end the run");
        } finally {
            leave(h, party);
        }
        h.succeed();
    }

    // Real deaths through LivingDeathEvent, on the shared server data.
    @GameTest(template = "empty", batch = "run_end")
    public static void lastRealDeathEndsRun(GameTestHelper h) {
        DungeonSavedData data = DungeonSavedData.get(h.getLevel());
        h.assertTrue(data.present() && !data.runOver(), "needs a dungeon with a running run");
        // Players left online by other tests would count as living teammates.
        Map<ServerPlayer, GameType> others = new HashMap<>();
        for (ServerPlayer p : List.copyOf(h.getLevel().getServer().getPlayerList().getPlayers())) {
            others.put(p, p.gameMode.getGameModeForPlayer());
            p.setGameMode(GameType.SPECTATOR);
        }
        List<ServerPlayer> party = new ArrayList<>();
        CompoundTag before = data.save(new CompoundTag());
        try {
            ServerPlayer first = join(h, party);
            ServerPlayer last = join(h, party);
            first.kill();
            h.assertTrue(first.isDeadOrDying() && !data.runOver(), "a living teammate must keep the run");

            last.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            last.hurt(last.damageSources().generic(), 1000F);
            h.assertTrue(last.isAlive() && !data.runOver(), "a totem must keep the run");

            last.kill();
            h.assertTrue(last.isDeadOrDying() && data.runOver(), "the last death must end the run");
        } finally {
            leave(h, party);
            others.forEach(ServerPlayer::setGameMode);
            restore(data, before);
        }
        h.succeed();
    }

    /** Clears the flag with set(), then puts the shared room states back. */
    private static void restore(DungeonSavedData data, CompoundTag before) {
        DungeonSavedData old = DungeonSavedData.load(before);
        data.set(old.seed(), old.floor());
        for (int id : old.knownRooms()) data.setState(id, old.state(id));
    }

    private static ServerPlayer join(GameTestHelper h, List<ServerPlayer> party) {
        var server = h.getLevel().getServer();
        UUID id = UUID.randomUUID();
        ServerPlayer p = new ServerPlayer(server, h.getLevel(), new GameProfile(id, "re" + id.toString().substring(0, 8)));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        party.add(p);
        return p;
    }

    private static void leave(GameTestHelper h, List<ServerPlayer> party) {
        party.forEach(h.getLevel().getServer().getPlayerList()::remove);
    }
}
