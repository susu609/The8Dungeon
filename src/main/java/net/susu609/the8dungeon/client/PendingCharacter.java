package net.susu609.the8dungeon.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.network.ServerboundCharacterPacket;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT
)
public final class PendingCharacter {

    private static ServerboundCharacterPacket pending;

    public static void set(CharacterCreation creation) {
        pending = new ServerboundCharacterPacket(creation);
    }

    public static ServerboundCharacterPacket take() {
        ServerboundCharacterPacket packet = pending;
        pending = null;
        return packet;
    }

    public static void clear() {
        pending = null;
    }

    @SubscribeEvent
    public static void onClientLogin(
            ClientPlayerNetworkEvent.LoggingIn event
    ) {
        ServerboundCharacterPacket packet = take();

        if (packet != null) {
            Susu609Mod.PACKET_HANDLER.sendToServer(packet);
        }
    }
}