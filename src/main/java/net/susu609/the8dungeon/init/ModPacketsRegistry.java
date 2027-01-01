package net.susu609.the8dungeon.init;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.*;

/**
 * Every packet of the mod. The order gives each
 * packet its id, so changing it needs a new
 * Susu609Mod.PROTOCOL_VERSION.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModPacketsRegistry {
    private ModPacketsRegistry() {
    }

    @SubscribeEvent
    public static void onCommonSetup(
            FMLCommonSetupEvent event) {
        Susu609Mod.addNetworkMessage(
                ClientboundDungeonSeedPacket.class,
                ClientboundDungeonSeedPacket::encode,
                ClientboundDungeonSeedPacket::new,
                ClientboundDungeonSeedPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundEffectStacksPacket.class,
                ClientboundEffectStacksPacket::encode,
                ClientboundEffectStacksPacket::new,
                ClientboundEffectStacksPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundEventResultPacket.class,
                ClientboundEventResultPacket::encode,
                ClientboundEventResultPacket::new,
                ClientboundEventResultPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundOpenEventPacket.class,
                ClientboundOpenEventPacket::encode,
                ClientboundOpenEventPacket::new,
                ClientboundOpenEventPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundResourcesPacket.class,
                ClientboundResourcesPacket::encode,
                ClientboundResourcesPacket::new,
                ClientboundResourcesPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundRunOverPacket.class,
                ClientboundRunOverPacket::encode,
                ClientboundRunOverPacket::new,
                ClientboundRunOverPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundRuneListPacket.class,
                ClientboundRuneListPacket::encode,
                ClientboundRuneListPacket::new,
                ClientboundRuneListPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ClientboundVisitedRoomsPacket.class,
                ClientboundVisitedRoomsPacket::encode,
                ClientboundVisitedRoomsPacket::new,
                ClientboundVisitedRoomsPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
        Susu609Mod.addNetworkMessage(
                ServerboundCharacterPacket.class,
                ServerboundCharacterPacket::encode,
                ServerboundCharacterPacket::new,
                ServerboundCharacterPacket::handle,
                NetworkDirection.PLAY_TO_SERVER);
        Susu609Mod.addNetworkMessage(
                ServerboundEventChoicePacket.class,
                ServerboundEventChoicePacket::encode,
                ServerboundEventChoicePacket::new,
                ServerboundEventChoicePacket::handle,
                NetworkDirection.PLAY_TO_SERVER);
        // Recordings keep the ids, so new
        // packets go to the end.
        Susu609Mod.addNetworkMessage(
                ClientboundReplayGuiPacket.class,
                ClientboundReplayGuiPacket::encode,
                ClientboundReplayGuiPacket::new,
                ClientboundReplayGuiPacket::handle,
                NetworkDirection.PLAY_TO_CLIENT);
    }
}
