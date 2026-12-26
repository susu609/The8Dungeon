package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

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
}
