package net.susu609.the8dungeon.autoplay;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads what happened from the packets between the bot and the server, as a real client would.
 * Every packet is counted; only those that tell something about the fight get a line.
 */
final class PacketLog {
    private static final byte EVENT_DEATH = 3;

    private final BotPlayer bot;
    private final Map<String, Integer> counts = new TreeMap<>();

    PacketLog(BotPlayer bot) {
        this.bot = bot;
    }

    void toServer(Packet<?> packet, String meaning) {
        count("C->S ", nameOf(packet));
        AutoPlay.note("C->S", nameOf(packet) + ": " + meaning);
    }

    void toClient(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(this::toClient);
            return;
        }
        if (bot.recorder() != null) bot.recorder().save(packet);
        String name = packet instanceof ClientboundCustomPayloadPacket custom ? modPacketName(custom)
                : nameOf(packet);
        count("S->C ", name);
        String meaning = meaningOf(packet);
        if (meaning != null) AutoPlay.note("S->C", name + ": " + meaning);
    }

    List<String> totals() {
        return counts.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).toList();
    }

    private void count(String direction, String name) {
        counts.merge(direction + name, 1, Integer::sum);
    }

    /** Keeps the outer class, for example ClientboundMoveEntityPacket$Pos. */
    private static String nameOf(Packet<?> packet) {
        String name = packet.getClass().getName();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    /** The first byte of a mod packet is its index in ModPacketsRegistry. */
    private static String modPacketName(ClientboundCustomPayloadPacket packet) {
        FriendlyByteBuf data = packet.getData();
        boolean ours = packet.getIdentifier().getNamespace().equals(Susu609Mod.MODID) && data.isReadable();
        return ours ? Susu609Mod.messageName(data.getByte(data.readerIndex()))
                : packet.getIdentifier().toString();
    }

    private @Nullable String meaningOf(Packet<?> packet) {
        if (packet instanceof ClientboundSetHealthPacket p) return "my health is " + p.getHealth();
        if (packet instanceof ClientboundDamageEventPacket p)
            return name(p.entityId()) + " was hurt by " + (p.sourceCauseId() < 0 ? "no one" : name(p.sourceCauseId()));
        if (packet instanceof ClientboundEntityEventPacket p && p.getEventId() == EVENT_DEATH) {
            Entity dead = p.getEntity(bot.level());
            return dead == null ? null : AutoPlay.nameOf(dead) + " died";
        }
        if (packet instanceof ClientboundAnimatePacket p && p.getAction() == ClientboundAnimatePacket.SWING_MAIN_HAND)
            return name(p.getId()) + " swings";
        if (packet instanceof ClientboundTakeItemEntityPacket p)
            return name(p.getPlayerId()) + " picks up " + p.getAmount() + " from " + name(p.getItemId());
        if (packet instanceof ClientboundUpdateMobEffectPacket p)
            return name(p.getEntityId()) + " has " + p.getEffect().getDescriptionId() + " level " + (p.getEffectAmplifier() + 1);
        if (packet instanceof ClientboundAddEntityPacket p && p.getType() == EntityType.ARROW)
            return name(p.getId()) + " shot by " + name(p.getData());
        if (packet instanceof ClientboundSetEntityDataPacket p) return gateState(p.id());
        return null;
    }

    private @Nullable String gateState(int id) {
        return bot.level().getEntity(id) instanceof GateEntity gate
                ? "gate#" + id + " is " + (gate.isLocked() ? "locked" : gate.isOpen() ? "open" : "closed") : null;
    }

    private String name(int entityId) {
        Entity entity = ((ServerLevel) bot.level()).getEntity(entityId);
        return entity == null ? "entity#" + entityId : AutoPlay.nameOf(entity);
    }
}
