package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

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
}