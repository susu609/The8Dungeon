package net.susu609.the8dungeon.autoplay;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket;
import net.susu609.the8dungeon.replay.ReplayGuiLog;
import net.susu609.the8dungeon.replay.ReplayWriter;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Records one run for the Replay Mod. The server never tells a client about its own body, so the
 * packets that other players would get about the bot are added here.
 */
final class BotRecorder {
    private static final int MS_PER_TICK = 50;

    private final BotPlayer bot;
    private final ReplayWriter writer;
    private final ReplayGuiLog gui =
            new ReplayGuiLog(this::save);
    private final Map<EquipmentSlot, ItemStack> shown = new EnumMap<>(EquipmentSlot.class);
    private int ticks;

    BotRecorder(BotPlayer bot, Path file) {
        this.bot = bot;
        this.writer = new ReplayWriter(file, bot);
    }

    void save(Packet<?> packet) {
        writer.save(packet, ticks * MS_PER_TICK);
    }

    /** Call once the bot stands at its start, after the join packets. */
    void showBot() {
        save(new ClientboundAddPlayerPacket(bot));
        var data = bot.getEntityData().getNonDefaultValues();
        if (data != null) save(new ClientboundSetEntityDataPacket(bot.getId(), data));
        showMovement();
    }

    void tick() {
        ticks++;
        showMovement();
    }

    private void showMovement() {
        gui.update(bot.getInventory(),
                ClientboundReplayGuiPacket.Gui.CLOSED);
        save(new ClientboundTeleportEntityPacket(bot));
        save(new ClientboundRotateHeadPacket(bot, (byte) (bot.getYHeadRot() * 256F / 360F)));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = bot.getItemBySlot(slot);
            if (ItemStack.matches(shown.getOrDefault(slot, ItemStack.EMPTY), stack)) continue;
            shown.put(slot, stack.copy());
            save(new ClientboundSetEquipmentPacket(bot.getId(), List.of(Pair.of(slot, stack.copy()))));
        }
    }

    void showSwing() {
        save(new ClientboundAnimatePacket(bot, ClientboundAnimatePacket.SWING_MAIN_HAND));
    }

    void mark(String name) {
        writer.mark(name, ticks * MS_PER_TICK, bot);
    }

    void close(String title) {
        writer.close(title);
    }
}
