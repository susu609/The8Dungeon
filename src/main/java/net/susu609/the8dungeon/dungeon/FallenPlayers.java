package net.susu609.the8dungeon.dungeon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Co-op: a player who dies while a teammate lives watches that teammate,
 * and returns when the party clears a room.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class FallenPlayers {
    private static final String TAG = "susu609_fallen";
    private static final float REVIVE_HEALTH = 0.5F;
    private static final int HINT_INTERVAL = 40;   // the action bar text fades after 60 ticks

    private FallenPlayers() {
    }

    /** Takes part in the run: neither creative nor watching. */
    public static boolean isParticipant(ServerPlayer player) {
        return !player.isCreative() && !player.isSpectator();
    }

    public static boolean isFallen(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(TAG);
    }

    // PERSISTED_NBT_TAG is saved with the player, so leaving and joining again is not a free revive.
    private static void setFallen(ServerPlayer player, boolean fallen) {
        CompoundTag root = player.getPersistentData();
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (fallen) kept.putBoolean(TAG, true);
        else kept.remove(TAG);
        root.put(Player.PERSISTED_NBT_TAG, kept);
    }

    /**
     * Replaces a death that the caller has just canceled: no respawn screen and no dropped items.
     * Effects stay until the revive, because the killing blow may come from the effect being ticked.
     */
    static void fall(ServerPlayer player) {
        Component message = player.getCombatTracker().getDeathMessage();
        setFallen(player, true);
        player.setHealth(1F);
        player.closeContainer();
        player.setGameMode(GameType.SPECTATOR);
        // RoomCombat.wake sets targets directly, so no goal is there to drop them.
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32),
                m -> m.getTarget() == player)) mob.setTarget(null);
        player.server.getPlayerList().broadcastSystemMessage(message, false);
    }

    /**
     * Brings every online fallen player back next to a living teammate,
     * preferably one inside {@code room}; at the start room when nobody is alive.
     */
    static void reviveAll(ServerLevel level, DungeonView view, @Nullable DungeonLayout.Room room) {
        List<ServerPlayer> online = List.copyOf(level.getServer().getPlayerList().getPlayers());
        AABB box = room == null ? null : DungeonBuilder.roomBox(view.origin(), room);
        ServerPlayer mate = null;
        for (ServerPlayer p : online)
            if (isLiving(p, level) && (mate == null || box != null && box.contains(p.position()))) mate = p;
        Vec3 pos = mate == null ? DungeonService.startPos(view.layout()) : mate.position();
        for (ServerPlayer p : online)
            if (isFallen(p)) revive(p, level, pos);
    }

    private static void revive(ServerPlayer player, ServerLevel level, Vec3 pos) {
        setFallen(player, false);
        player.setGameMode(GameType.SURVIVAL);   // also gives the camera back
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), 0F);
        player.removeAllEffects();
        player.clearFire();
        player.fallDistance = 0F;
        player.setHealth(player.getMaxHealth() * REVIVE_HEALTH);
        player.server.getPlayerList().broadcastSystemMessage(
                Component.translatable("message.susu609.fallen.revived", player.getDisplayName()), false);
    }

    private static boolean isLiving(ServerPlayer player, ServerLevel level) {
        return isParticipant(player) && player.isAlive() && player.serverLevel() == level;
    }

    // The camera stays on a teammate: a free spectator could scout closed rooms for the party.
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!player.isSpectator() || !isFallen(player)) return;

        if (!(player.getCamera() instanceof ServerPlayer watched) || watched == player
                || !isLiving(watched, player.serverLevel()) || watched.hasDisconnected()) {
            ServerPlayer mate = player.server.getPlayerList().getPlayers().stream()
                    .filter(p -> isLiving(p, player.serverLevel())).findFirst().orElse(null);
            player.setCamera(mate);
        }
        if (player.tickCount % HINT_INTERVAL == 0)
            player.displayClientMessage(player.getCamera() == player
                    ? Component.translatable("message.susu609.fallen.waiting")
                    : Component.translatable("message.susu609.fallen.watching", player.getCamera().getDisplayName()), true);
    }
}
