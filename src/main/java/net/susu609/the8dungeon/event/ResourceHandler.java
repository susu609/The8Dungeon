package net.susu609.the8dungeon.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.stat.EntityResources;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.network.ClientboundResourcesPacket;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class ResourceHandler {
    private static final float SPRINT_COST = 2F / 20F;
    @SubscribeEvent
    public static void onLivingTick(
            LivingEvent.LivingTickEvent event
    ) {
        LivingEntity entity = event.getEntity();

        if (entity.level().isClientSide()) return;
        if (!entity.isAlive()) return;

        if (entity.getAttribute(
                ModAttributesRegistry.MAX_MANA.get()
        ) == null) return;

        EntityResources.tick(entity);

        if (entity instanceof ServerPlayer player) {
            handleSprint(player);

            if (player.tickCount % 5 == 0) {
                sync(player);
            }
        }
    }
    private static void handleSprint(ServerPlayer player) {
        if (!DungeonView.isPlaying(player)) return;

        if (!player.isSprinting()) return;

        if (!EntityResources.consumeStamina(player, SPRINT_COST)) {
            player.setSprinting(false);
        }
    }
    public static void sync(ServerPlayer player) {
        Susu609Mod.PACKET_HANDLER.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ClientboundResourcesPacket(
                        EntityResources.getMana(player),
                        EntityResources.getMaxMana(player),
                        EntityResources.getStamina(player),
                        EntityResources.getMaxStamina(player)
                )
        );
    }
}