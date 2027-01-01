package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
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
        // Built from this layout? Another
        // test may have left its own seed in
        // the save.
        h.assertTrue(level.getBlockState(
                                BlockPos.containing(
                                        DungeonBuilder.doorCenter(
                                                door,
                                                view.origin())))
                        .isAir(),
                "Saved seed does not match " +
                        "the built dungeon; " +
                        "delete run/world");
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

    @GameTest(template = "empty", batch = "p1_lifecycle")
    public static void splitKeepsEncounterAndSharedGateLocked(GameTestHelper h) {
        var level = h.getLevel();
        var view = DungeonView.of(level);
        if (view == null) throw new IllegalStateException("Dungeon required");
        var room = view.layout().start();
        var door = view.layout().doors().stream()
                .filter(d -> d.oppositeRoom(room.id()) >= 0).findFirst().orElseThrow();
        int neighbor = door.oppositeRoom(room.id());
        var data = view.data();
        var original = data.state(room.id());
        var originalNeighbor = data.state(neighbor);
        Vec3 pos = DungeonBuilder.roomCenter(view.origin(), room);
        Vec3 center = DungeonBuilder.doorCenter(door, view.origin());
        level.getChunk((int) Math.floor(pos.x) >> 4, (int) Math.floor(pos.z) >> 4);
        level.getChunk((int) Math.floor(center.x) >> 4, (int) Math.floor(center.z) >> 4);
        var box = DungeonBuilder.roomBox(view.origin(), room);
        var existing = level.getEntitiesOfClass(GateEntity.class, box.inflate(1));
        var locked = existing.stream().map(GateEntity::isLocked).toList();
        var open = existing.stream().map(GateEntity::isOpen).toList();
        String tag = RoomTag.of(room);
        var parent = EntityType.SLIME.create(level);
        var cow = EntityType.COW.create(level);
        var gate = ModEntitiesRegistry.GATE.get().create(level);
        h.assertTrue(RoomCombat.aliveExcept(level, view, room, null) == 0, "start must be empty");
        try {
            data.setState(room.id(), RoomState.COMBAT);
            data.setState(neighbor, RoomState.COMBAT);
            parent.addTag(tag);
            RoomMob.SLIME.equip(parent);
            RoomMob.sizeSlime(parent, 2);
            parent.setNoAi(true);
            parent.moveTo(pos);
            level.addFreshEntity(parent);
            cow.addTag(tag);
            cow.moveTo(pos.add(1, 0, 0));
            level.addFreshEntity(cow);
            gate.setPos(center.x, center.y, center.z);
            gate.setYRot(door.east() ? 90 : 0);
            gate.setLocked(true);
            level.addFreshEntity(gate);
            parent.kill();
            cow.kill();
            h.assertTrue(data.state(room.id()) == RoomState.COMBAT, "cleared before split");
            h.assertTrue(RoomCombat.aliveExcept(level, view, room, null) == 1,
                    "dying parent not counted");
            // Invoke the actual vanilla split now, rather than waiting for the death animation.
            parent.remove(Entity.RemovalReason.KILLED);
            var children = level.getEntitiesOfClass(Slime.class, box,
                    s -> s.isAlive() && s.getTags().contains(tag));
            h.assertTrue(children.size() >= 2 && data.state(room.id()) == RoomState.COMBAT,
                    "split did not retain encounter");
            for (Slime child : children) child.kill();
            h.assertTrue(data.state(room.id()) == RoomState.CLEARED, "last child did not clear room");
            h.assertTrue(gate.isLocked() && !gate.isOpen(), "adjacent combat gate was opened");
        } finally {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m.getTags().contains(tag)))
                mob.discard();
            if (!parent.isRemoved()) parent.discard();
            cow.discard();
            gate.discard();
            data.setState(room.id(), original);
            data.setState(neighbor, originalNeighbor);
            for (int i = 0; i < existing.size(); i++) {
                existing.get(i).setLocked(locked.get(i));
                existing.get(i).setOpen(open.get(i));
            }
        }
        h.succeed();
    }

    /**
     * Vanilla discards a creeper that blows
     * up: no death event, yet the room must
     * open.
     */
    @GameTest(template = "empty",
            batch = "creeper_clear")
    public static void lastCreeperExplodingClearsRoom(
            GameTestHelper h) {
        var level = h.getLevel();
        var view = DungeonView.of(level);
        if (view == null)
            throw new IllegalStateException(
                    "Dungeon required");
        var room = view.layout().start();
        var data = view.data();
        var original = data.state(room.id());
        Vec3 pos = DungeonBuilder.roomCenter(
                view.origin(), room);
        level.getChunk(
                (int) Math.floor(pos.x) >> 4,
                (int) Math.floor(pos.z) >> 4);
        try {
            data.setState(room.id(),
                    RoomState.COMBAT);
            roomCreeper(level, room,
                    pos).discard();
            h.assertTrue(
                    data.state(room.id()) ==
                            RoomState.COMBAT,
                    "a removed creeper " +
                            "cleared the room");
            Creeper creeper =
                    roomCreeper(level, room,
                            pos);
            creeper.ignite();
            for (int i = 0;
                 i < 40 && !creeper.isRemoved();
                 i++)
                creeper.tick();
            h.assertTrue(creeper.isRemoved(),
                    "creeper did not explode");
            h.assertTrue(
                    data.state(room.id()) ==
                            RoomState.CLEARED,
                    "exploded creeper kept " +
                            "the room locked");
        } finally {
            data.setState(room.id(), original);
        }
        h.succeed();
    }

    private static Creeper roomCreeper(
            ServerLevel level,
            DungeonLayout.Room room, Vec3 pos) {
        Creeper creeper =
                EntityType.CREEPER.create(
                        level);
        creeper.addTag(RoomTag.of(room));
        creeper.setNoAi(true);
        creeper.moveTo(pos);
        level.addFreshEntity(creeper);
        return creeper;
    }

    @GameTest(template = "empty",
            batch = "creeper_clear")
    public static void naturalSpawningIsOff(
            GameTestHelper h) {
        h.assertTrue(
                !h.getLevel().getGameRules()
                        .getBoolean(
                                GameRules.RULE_DOMOBSPAWNING),
                "natural mobs can spawn in " +
                        "the dungeon");
        h.succeed();
    }
}
