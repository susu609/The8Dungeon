package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;

import java.util.function.Supplier;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public record ClientboundResourcesPacket(
        float mana,
        float maxMana,
        float stamina,
        float maxStamina
) {

    // Snapshot chỉ dùng cho HUD phía client.
    private static ClientboundResourcesPacket snapshot =
            new ClientboundResourcesPacket(0, 0, 0, 0);

    public static ClientboundResourcesPacket snapshot() {
        return snapshot;
    }

    public static void clear() {
        snapshot = new ClientboundResourcesPacket(0, 0, 0, 0);
    }

    public ClientboundResourcesPacket(FriendlyByteBuf buf) {
        this(
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat()
        );
    }

    public static void encode(
            ClientboundResourcesPacket packet,
            FriendlyByteBuf buf
    ) {
        buf.writeFloat(packet.mana());
        buf.writeFloat(packet.maxMana());
        buf.writeFloat(packet.stamina());
        buf.writeFloat(packet.maxStamina());
    }

    public static void handle(
            ClientboundResourcesPacket packet,
            Supplier<NetworkEvent.Context> supplier
    ) {
        NetworkEvent.Context ctx = supplier.get();

        if (ctx.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            ctx.enqueueWork(() -> snapshot = packet);
        }

        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(
            FMLCommonSetupEvent event
    ) {
        Susu609Mod.addNetworkMessage(
                ClientboundResourcesPacket.class,
                ClientboundResourcesPacket::encode,
                ClientboundResourcesPacket::new,
                ClientboundResourcesPacket::handle
        );
    }
}