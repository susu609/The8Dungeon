package net.susu609.the8dungeon.autoplay;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * Connection of a bot: no socket, so a packet for the client goes to the PacketLog and ends there.
 * The EmbeddedChannel is only there because Forge reads channel() while a player joins.
 */
final class BotConnection extends Connection {

    private final PacketLog log;

    BotConnection(PacketLog log) {
        super(PacketFlow.SERVERBOUND);
        this.log = log;
        new EmbeddedChannel(this);
    }

    @Override
    public void send(Packet<?> packet) {
        log.toClient(packet);
    }

    @Override
    public void send(Packet<?> packet, PacketSendListener listener) {
        log.toClient(packet);
    }

    @Override
    public void disconnect(Component reason) {
    }

    @Override
    public void setReadOnly() {
    }

    @Override
    public void handleDisconnection() {
    }

    @Override
    public boolean isConnected() {
        return true;
    }
}
