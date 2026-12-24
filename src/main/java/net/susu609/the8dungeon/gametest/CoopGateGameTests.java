package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

import java.util.UUID;

@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class CoopGateGameTests {
    @GameTest(template = "empty",
            batch = "coop_gate")
    public static void lockedGateAllowsReentryOnly(
            GameTestHelper h) {
        var level = h.getLevel();
        var view = DungeonView.of(level);
        if (view == null)
            throw new IllegalStateException(
                    "Dungeon required");
        var start = view.layout().start();
        var door =
                view.layout().doors().stream()
                        .filter(d ->
                                d.oppositeRoom(
                                        start.id()) >=
                                        0)
                        .findFirst()
                        .orElseThrow();
        int id = door.oppositeRoom(start.id());
        var room = view.room(id);
        var data = view.data();
        var original = data.state(id);
        var pending = data.rewardPending(id);
        boolean done = data.rewardDone(id);
        Vec3 center =
                DungeonBuilder.doorCenter(door,
                        view.origin());
        Vec3 outside = center.add(
                DungeonBuilder.roomCenter(
                                view.origin()
                                , start)
                        .subtract(center)
                        .normalize().scale(2));
        GateEntity gate =
                ModEntitiesRegistry.GATE.get()
                        .create(level);
        gate.setPos(center.x, center.y,
                center.z);
        gate.setYRot(door.east() ? 90 : 0);
        gate.setLocked(true);
        var list = level.getServer()
                .getPlayerList();
        var p = new ServerPlayer(
                level.getServer(), level,
                new GameProfile(
                        UUID.randomUUID(),
                        "gate-test"));
        var connection = new Connection(
                PacketFlow.SERVERBOUND);
        var channel =
                new EmbeddedChannel(connection);
        list.placeNewPlayer(connection, p);
        try {
            p.setGameMode(GameType.SURVIVAL);
            p.moveTo(outside);
            data.setState(id, RoomState.HIDDEN);
            gate.interact(p,
                    InteractionHand.MAIN_HAND);
            h.assertTrue(p.position()
                            .equals(outside),
                    "Entered hidden room");
            data.setState(id, RoomState.COMBAT);
            for (int i = 0; i < 2; i++) {
                // The second return models
                // the position after
                // respawn, not a death event.
                p.moveTo(outside);
                gate.interact(p,
                        InteractionHand.MAIN_HAND);
                Vec3 inside = p.position();
                h.assertTrue(
                        DungeonBuilder.roomBox(
                                view.origin(),
                                room).contains(
                                inside),
                        "Entry failed");
                gate.interact(p,
                        InteractionHand.MAIN_HAND);
                h.assertTrue(p.position()
                                .equals(inside),
                        "Escaped combat");
                h.assertTrue(gate.isLocked() &&
                                !gate.isOpen(),
                        "Gate changed");
                h.assertTrue(data.state(id) ==
                                RoomState.COMBAT &&
                                data.rewardPending(
                                        id) == pending
                                &&
                                data.rewardDone(id) ==
                                        done,
                        "Encounter or reward " +
                                "changed");
            }
        } finally {
            data.setState(id, original);
            list.remove(p);
            channel.finishAndReleaseAll();
            gate.discard();
        }
        h.succeed();
    }
}
