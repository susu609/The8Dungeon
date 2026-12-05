package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.rune.ClientRuneState;

import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: toàn bộ danh sách Rune
 * của người chơi (gửi cả list cho đơn giản).
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientboundRuneListPacket {
    public final List<String> runes;

    public ClientboundRuneListPacket(
            List<String> runes) {
        this.runes = List.copyOf(runes);
    }

    public ClientboundRuneListPacket(
            FriendlyByteBuf buf) {
        this.runes = buf.readList(
                FriendlyByteBuf::readUtf);
    }

    public static void encode(
            ClientboundRuneListPacket p,
            FriendlyByteBuf buf) {
        buf.writeCollection(p.runes,
                FriendlyByteBuf::writeUtf);
    }

    public static void handle(
            ClientboundRuneListPacket p,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx =
                supplier.get();
        ctx.enqueueWork(
                () -> ClientRuneState.runes =
                        p.runes);
        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(
            FMLCommonSetupEvent event) {
        Susu609Mod.addNetworkMessage(
                ClientboundRuneListPacket.class,
                ClientboundRuneListPacket::encode,
                ClientboundRuneListPacket::new,
                ClientboundRuneListPacket::handle);
    }
}
