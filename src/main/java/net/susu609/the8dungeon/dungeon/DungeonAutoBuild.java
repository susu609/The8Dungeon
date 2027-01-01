package net.susu609.the8dungeon.dungeon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
/**
 * Dựng dungeon một lần khi server khởi động xong (world mới).
 * Lúc này vùng spawn đã nạp sẵn, chưa có người chơi, nên ánh sáng kịp tính trước khi ai đó vào.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class DungeonAutoBuild {

    private DungeonAutoBuild() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();

        setupGameRules(server);

        ServerLevel level = server.overworld();
        DungeonSavedData data = DungeonSavedData.get(level);

        if (data.present()) return;

        try {
            DungeonService.build(level, level.getSeed());
        } catch (IllegalStateException | IllegalArgumentException e) {
            Susu609Mod.LOGGER.error("Không dựng được dungeon", e);
        }
    }
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        player.setGameMode(FallenPlayers.isFallen(player) ? GameType.SPECTATOR : GameType.SURVIVAL);
    }
    private static void setupGameRules(MinecraftServer server) {
        server.getGameRules()
                .getRule(GameRules.RULE_NATURAL_REGENERATION)
                .set(false, server);

        // Only the mobs of the rooms: no
        // phantoms, patrols or other natural
        // spawns.
        server.getGameRules()
                .getRule(
                        GameRules.RULE_DOMOBSPAWNING)
                .set(false, server);

        server.setDefaultGameType(GameType.SURVIVAL);
    }
}
