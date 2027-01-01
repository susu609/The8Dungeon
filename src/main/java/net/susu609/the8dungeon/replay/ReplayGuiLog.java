package net.susu609.the8dungeon.replay;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.network.NetworkDirection;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket.Gui;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Adds the inventory and the open screen of
 * one player to one recording, each time
 * they change.
 */
public final class ReplayGuiLog {
    private final Consumer<Packet<?>> recording;
    private byte[] last = {};

    public ReplayGuiLog(
            Consumer<Packet<?>> recording) {
        this.recording = recording;
    }

    private static byte[] bytes(
            ClientboundReplayGuiPacket packet) {
        FriendlyByteBuf buf =
                new FriendlyByteBuf(
                        Unpooled.buffer());
        try {
            ClientboundReplayGuiPacket.encode(
                    packet, buf);
            byte[] bytes =
                    new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    public void update(Inventory inventory,
                       Gui gui) {
        ClientboundReplayGuiPacket packet =
                ClientboundReplayGuiPacket.of(
                        inventory, gui);
        byte[] now = bytes(packet);
        if (Arrays.equals(now, last)) return;
        last = now;
        recording.accept(
                Susu609Mod.PACKET_HANDLER.toVanillaPacket(
                        packet,
                        NetworkDirection.PLAY_TO_CLIENT));
    }
}
