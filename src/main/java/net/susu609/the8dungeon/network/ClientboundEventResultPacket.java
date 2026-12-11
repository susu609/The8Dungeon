package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.EventClientHandler;
import net.susu609.the8dungeon.world.level.block.entity.event.EventResolution;

import java.util.function.Supplier;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public record ClientboundEventResultPacket(
        int entityId,
        EventResolution result
) {

    public ClientboundEventResultPacket(
            FriendlyByteBuf buf) {

        this(
                buf.readVarInt(),
                buf.readEnum(
                        EventResolution.class)
        );
    }

    public static void encode(
            ClientboundEventResultPacket packet,
            FriendlyByteBuf buf) {

        buf.writeVarInt(packet.entityId());
        buf.writeEnum(packet.result());
    }

    public static void handle(
            ClientboundEventResultPacket packet,
            Supplier<NetworkEvent.Context> supplier) {

        NetworkEvent.Context ctx =
                supplier.get();

        if (ctx.getDirection() !=
                NetworkDirection.PLAY_TO_CLIENT) {
            ctx.setPacketHandled(true);
            return;
        }

        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(
                        Dist.CLIENT,
                        () -> () -> EventClientHandler.result(
                                packet)
                )
        );

        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(
            FMLCommonSetupEvent event) {

        Susu609Mod.addNetworkMessage(
                ClientboundEventResultPacket.class,
                ClientboundEventResultPacket::encode,
                ClientboundEventResultPacket::new,
                ClientboundEventResultPacket::handle
        );
    }
}