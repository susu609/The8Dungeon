package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.client.gui.EventClientHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record ClientboundOpenEventPacket(
        int entityId,
        String title,
        List<EventChoiceView> choices
) {
    public ClientboundOpenEventPacket(
            FriendlyByteBuf buf) {

        this(
                buf.readVarInt(),
                buf.readUtf(128),
                readChoices(buf)
        );
    }

    public static void encode(
            ClientboundOpenEventPacket packet,
            FriendlyByteBuf buf) {

        buf.writeVarInt(packet.entityId());
        buf.writeUtf(packet.title(), 128);
        buf.writeVarInt(
                packet.choices().size());

        for (EventChoiceView choice :
                packet.choices()) {
            buf.writeUtf(choice.id(), 64);
            buf.writeDouble(choice.chance());
        }
    }

    private static List<EventChoiceView> readChoices(
            FriendlyByteBuf buf) {

        int count = buf.readVarInt();

        if (count < 0 || count > 16) {
            throw new IllegalArgumentException(
                    "Invalid event choice count"
            );
        }

        List<EventChoiceView> choices =
                new ArrayList<>();

        for (int i = 0; i < count; i++) {

            choices.add(new EventChoiceView(
                    buf.readUtf(64),
                    buf.readDouble()
            ));
        }

        return List.copyOf(choices);
    }

    public static void handle(
            ClientboundOpenEventPacket packet,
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
                        () -> () -> EventClientHandler.open(
                                packet)
                )
        );

        ctx.setPacketHandled(true);
    }
}
