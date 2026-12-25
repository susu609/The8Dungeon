package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.RunOverClientHandler;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;

import java.util.function.Supplier;

/**
 * Summary of a finished run. Runes are not included: the client already has its own list.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public record ClientboundRunOverPacket(Component cause, int floor, int cleared, int total) {

    public ClientboundRunOverPacket(FriendlyByteBuf buf) {
        this(buf.readComponent(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    /** The start room is cleared from the beginning, so it is left out of both counts. */
    public static ClientboundRunOverPacket of(DungeonView view) {
        int start = view.layout().start().id();
        int cleared = (int) view.layout().rooms().stream()
                .filter(r -> r.id() != start && view.data().state(r.id()) == RoomState.CLEARED).count();
        return new ClientboundRunOverPacket(view.data().runOverCause(), view.data().floor(),
                cleared, view.layout().rooms().size() - 1);
    }

    public static void encode(ClientboundRunOverPacket packet, FriendlyByteBuf buf) {
        buf.writeComponent(packet.cause());
        buf.writeVarInt(packet.floor());
        buf.writeVarInt(packet.cleared());
        buf.writeVarInt(packet.total());
    }

    public static void handle(ClientboundRunOverPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        if (ctx.getDirection() == NetworkDirection.PLAY_TO_CLIENT)
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RunOverClientHandler.open(packet)));
        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(FMLCommonSetupEvent event) {
        Susu609Mod.addNetworkMessage(ClientboundRunOverPacket.class, ClientboundRunOverPacket::encode,
                ClientboundRunOverPacket::new, ClientboundRunOverPacket::handle);
    }
}
