package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonAutoBuild;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;
import net.susu609.the8dungeon.dungeon.DungeonService;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.FallenPlayers;
import net.susu609.the8dungeon.dungeon.RoomCombat;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.dungeon.RunEnd;
import net.susu609.the8dungeon.network.ClientboundRunOverPacket;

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
        data.endRun(Component.literal("first"));
        data.endRun(Component.literal("second"));
        h.assertTrue(data.runOver() && data.isDirty(), "endRun must set the flag and mark it for saving");

        CompoundTag tag = data.save(new CompoundTag());
        DungeonSavedData loaded = DungeonSavedData.load(tag);
        h.assertTrue(loaded.runOver(), "flag lost after reload");
        h.assertTrue(loaded.runOverCause().getString().equals("first"), "wrong cause after reload");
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
        Map<ServerPlayer, GameType> others = benchOthers(h);
        List<ServerPlayer> party = new ArrayList<>();
        CompoundTag before = data.save(new CompoundTag());
        try {
            ServerPlayer first = join(h, party);
            ServerPlayer last = join(h, party);
            first.kill();
            h.assertTrue(FallenPlayers.isFallen(first) && !data.runOver(), "a living teammate must keep the run");

            last.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            last.hurt(last.damageSources().generic(), 1000F);
            h.assertTrue(last.isAlive() && !data.runOver(), "a totem must keep the run");

            last.kill();
            h.assertTrue(last.isDeadOrDying() && data.runOver(), "the last death must end the run");
            h.assertTrue(data.runOverCause().getString().contains(last.getScoreboardName()), "cause must name the dead player");
        } finally {
            leave(h, party);
            others.forEach(ServerPlayer::setGameMode);
            restore(data, before);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "run_end")
    public static void fallenReturnsOnRoomClear(GameTestHelper h) {
        DungeonView view = DungeonView.of(h.getLevel());
        if (view == null) throw new IllegalStateException("Dungeon required");
        DungeonSavedData data = view.data();
        Map<ServerPlayer, GameType> others = benchOthers(h);
        List<ServerPlayer> party = new ArrayList<>();
        CompoundTag before = data.save(new CompoundTag());
        DungeonLayout.Room room = view.layout().rooms().stream()
                .filter(r -> view.layout().roleOf(r) == DungeonLayout.Role.SHOP).findFirst().orElseThrow();
        try {
            ServerPlayer fallen = join(h, party);
            ServerPlayer mate = join(h, party);
            mate.moveTo(DungeonBuilder.roomCenter(view.origin(), room));
            fallen.getInventory().add(new ItemStack(Items.BREAD, 3));
            fallen.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
            fallen.kill();
            h.assertTrue(fallen.isSpectator() && fallen.isAlive() && FallenPlayers.isFallen(fallen), "must watch, not die");
            h.assertTrue(fallen.getInventory().countItem(Items.BREAD) == 3, "falling must not drop items");

            FallenPlayers.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, fallen));
            h.assertTrue(fallen.getCamera() == mate, "camera must follow the living teammate");
            DungeonAutoBuild.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(fallen));
            h.assertTrue(fallen.isSpectator(), "joining again must not revive");

            data.setState(room.id(), RoomState.COMBAT);
            RoomCombat.clear(h.getLevel(), view, room);
            h.assertTrue(!fallen.isSpectator() && !FallenPlayers.isFallen(fallen) && fallen.getCamera() == fallen,
                    "room clear must bring the player back");
            h.assertTrue(fallen.getHealth() == fallen.getMaxHealth() * 0.5F, "revive health must be 50%");
            h.assertTrue(fallen.getActiveEffects().isEmpty(), "old effects must be gone");
            h.assertTrue(fallen.position().distanceTo(mate.position()) < 0.01, "must return next to the teammate");

            fallen.invulnerableTime = 0;   // no tick has passed since the first kill
            fallen.kill();
            mate.kill();
            h.assertTrue(data.runOver(), "everyone down must end the run");
            data.setState(room.id(), RoomState.COMBAT);
            RoomCombat.clear(h.getLevel(), view, room);
            h.assertTrue(FallenPlayers.isFallen(fallen), "a late clear must not revive after the run is over");
        } finally {
            leave(h, party);
            others.forEach(ServerPlayer::setGameMode);
            restore(data, before);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "run_end")
    public static void summaryCountsClearedRooms(GameTestHelper h) {
        DungeonSavedData data = new DungeonSavedData();
        data.set(42L);
        DungeonView view = new DungeonView(data, DungeonService.layout(42L), BlockPos.ZERO);
        int start = view.layout().start().id();
        int[] ids = view.layout().rooms().stream().mapToInt(DungeonLayout.Room::id).filter(id -> id != start).toArray();
        data.setState(start, RoomState.CLEARED);
        data.setState(ids[0], RoomState.CLEARED);
        data.setState(ids[1], RoomState.COMBAT);
        data.endRun(Component.literal("cause"));

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundRunOverPacket.encode(ClientboundRunOverPacket.of(view), buf);
        ClientboundRunOverPacket packet = new ClientboundRunOverPacket(buf);
        h.assertTrue(packet.floor() == 1 && packet.cleared() == 1 && packet.total() == ids.length,
                "the start room and the unfinished room must not count");
        h.assertTrue(packet.cause().getString().equals("cause") && !buf.isReadable(), "packet round trip");
        h.succeed();
    }

    /** Players left online by other tests would count as living teammates. */
    private static Map<ServerPlayer, GameType> benchOthers(GameTestHelper h) {
        Map<ServerPlayer, GameType> others = new HashMap<>();
        for (ServerPlayer p : List.copyOf(h.getLevel().getServer().getPlayerList().getPlayers())) {
            others.put(p, p.gameMode.getGameModeForPlayer());
            p.setGameMode(GameType.SPECTATOR);
        }
        return others;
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
