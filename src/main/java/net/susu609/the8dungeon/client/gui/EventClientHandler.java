package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.Minecraft;
import net.susu609.the8dungeon.client.gui.screens.EventScreen;
import net.susu609.the8dungeon.network.ClientboundOpenEventPacket;

public final class EventClientHandler {

    private EventClientHandler() {
    }

    public static void open(
            ClientboundOpenEventPacket packet) {

        Minecraft.getInstance().setScreen(
                new EventScreen(
                        packet.entityId(),
                        packet.title(),
                        packet.choices()
                )
        );
    }
}