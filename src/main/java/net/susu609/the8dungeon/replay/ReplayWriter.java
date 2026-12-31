package net.susu609.the8dungeon.replay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.login.ClientboundGameProfilePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.susu609.the8dungeon.Susu609Mod;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes the packets a player receives as a
 * Replay Mod file (.mcpr): a zip with
 * recording.tmcpr, one
 * record per packet (int milliseconds, int length, packet id and body), plus metaData.json and
 * markers.json. After the first disk error it gives up and the run goes on.
 */
public final class ReplayWriter {
    private static final int FORMAT_VERSION = 14;   // Minecraft 1.20.1

    private final Path file;
    private final JsonArray markers = new JsonArray();
    private ZipOutputStream zip;
    private DataOutputStream out;
    private int lastTime;

    public ReplayWriter(Path file,
                        ServerPlayer player) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
            zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(file)));
            zip.putNextEntry(new ZipEntry("recording.tmcpr"));
            out = new DataOutputStream(zip);
        } catch (IOException e) {
            giveUp(e);
        }
        // Every recording starts with the end of the login, as for a real client.
        write(ConnectionProtocol.LOGIN,
                new ClientboundGameProfilePacket(
                        player.getGameProfile()),
                0);
    }

    public void save(Packet<?> packet,
                     int time) {
        write(ConnectionProtocol.PLAY, packet, time);
    }

    private void write(ConnectionProtocol protocol, Packet<?> packet, int time) {
        if (out == null) return;
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(protocol.getPacketId(PacketFlow.CLIENTBOUND, packet));
            packet.write(buffer);
            lastTime = time;
            out.writeInt(time);
            out.writeInt(buffer.readableBytes());
            buffer.getBytes(0, out, buffer.readableBytes());
        } catch (IOException e) {
            giveUp(e);
        } finally {
            buffer.release();
        }
    }

    /** A named point on the time line of the replay. */
    public void mark(String name, int time,
                     Entity at) {
        JsonObject position = new JsonObject();
        position.addProperty("x", at.getX());
        position.addProperty("y", at.getY() + 3);
        position.addProperty("z", at.getZ());
        position.addProperty("yaw", at.getYRot());
        position.addProperty("pitch", 45F);
        position.addProperty("roll", 0F);
        JsonObject value = new JsonObject();
        value.addProperty("name", name);
        value.add("position", position);
        JsonObject marker = new JsonObject();
        marker.addProperty("realTimestamp", time);
        marker.add("value", value);
        markers.add(marker);
    }

    public void close(String title) {
        if (out == null) return;
        JsonObject meta = new JsonObject();
        meta.addProperty("singleplayer", false);
        meta.addProperty("serverName", title);
        meta.addProperty("customServerName", title);
        meta.addProperty("duration", lastTime);
        meta.addProperty("date", System.currentTimeMillis());
        meta.addProperty("mcversion", SharedConstants.getCurrentVersion().getName());
        meta.addProperty("fileFormat", "MCPR");
        meta.addProperty("fileFormatVersion", FORMAT_VERSION);
        meta.addProperty("protocol", SharedConstants.getCurrentVersion().getProtocolVersion());
        meta.addProperty("generator", "The8Dungeon auto play");
        meta.addProperty("selfId", -1);
        meta.add("players", new JsonArray());
        try {
            zip.closeEntry();
            addEntry("metaData.json", meta.toString());
            addEntry("markers.json", markers.toString());
            zip.close();
        } catch (IOException e) {
            giveUp(e);
        }
        out = null;
    }

    private void addEntry(String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private void giveUp(IOException e) {
        Susu609Mod.LOGGER.error("Could not write replay {}", file, e);
        out = null;
    }
}
