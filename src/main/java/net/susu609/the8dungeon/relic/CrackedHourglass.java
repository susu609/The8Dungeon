package net.susu609.the8dungeon.relic;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.world.combat.SlowedTime;

/** Slows time in the room the player stands in (see SlowedTime). */
public final class CrackedHourglass {
    public static final int SECONDS = 10;
    /** Used instead of the room outside the dungeon. */
    private static final double RADIUS = 8;

    private CrackedHourglass() {
    }

    public static boolean activate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        SlowedTime.start(level, area(player), SECONDS * 20);
        level.playSound(null, player.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.5F, 0.5F);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F,
                0.6F);
        return true;
    }

    private static AABB area(ServerPlayer player) {
        DungeonView view = DungeonView.of(player.serverLevel());
        DungeonLayout.Room room = view == null ? null
                : view.roomAtChunk(player.chunkPosition().x, player.chunkPosition().z);
        return room == null ? player.getBoundingBox().inflate(RADIUS)
                : DungeonBuilder.roomBox(view.origin(), room);
    }
}
