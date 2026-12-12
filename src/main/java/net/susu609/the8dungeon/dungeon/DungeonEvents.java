package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.event.EventPropEntity;
import net.susu609.the8dungeon.world.level.block.entity.event.JammedChestEntity;

public final class DungeonEvents {

    private DungeonEvents() {
    }

    public static long seedFor(
            WorldRandom world,
            int floor,
            int roomId) {

        return world.fork("event")
                .at(floor, roomId)
                .fork("resolution")
                .nextLong();
    }

    public static void spawn(
            ServerLevel level,
            DungeonLayout.Room room,
            BlockPos origin,
            WorldRandom world) {

        WorldRandom selectionRandom =
                world.fork("event")
                        .at(1, room.id())
                        .fork("type");

        EventType type =
                EventType.pick(selectionRandom);

        EventPropEntity event =
                type.create(level);

        if (event == null) {
            return;
        }

        Vec3 center =
                DungeonBuilder.roomCenter(
                        origin, room);

        long seed =
                seedFor(world, 1, room.id());

        event.moveTo(
                center.x,
                center.y,
                center.z,
                0F,
                0F
        );

        event.setEventSeed(seed);

        level.addFreshEntity(event);
    }
}