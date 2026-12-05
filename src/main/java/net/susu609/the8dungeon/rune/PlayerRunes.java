package net.susu609.the8dungeon.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundRuneListPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * Danh sách Rune người chơi đang có, KHÔNG
 * nằm trong inventory.
 * Lưu lười trong player.getPersistentData()
 * (tự ghi vào file người chơi), chưa cần
 * Capability.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class PlayerRunes {
    private static final String KEY =
            Susu609Mod.MODID + ":runes";

    private PlayerRunes() {
    }

    public static List<String> get(Player p) {
        List<String> out = new ArrayList<>();
        for (Tag t : p.getPersistentData()
                .getList(KEY, Tag.TAG_STRING))
            out.add(t.getAsString());
        return out;
    }

    public static void add(ServerPlayer p,
                           String runeId) {
        ListTag list = p.getPersistentData()
                .getList(KEY, Tag.TAG_STRING);
        list.add(StringTag.valueOf(runeId));
        p.getPersistentData().put(KEY, list);
        RuneEffects.refresh(p);
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        Susu609Mod.PACKET_HANDLER.send(
                PacketDistributor.PLAYER.with(
                        () -> p),
                new ClientboundRuneListPacket(
                        get(p)));
    }

    // persistentData KHÔNG tự giữ khi chết
    // -> copy sang người chơi mới.
    // (Nếu luật dungeon là chết mất Rune:
    // xoá hàm này.)
    @SubscribeEvent
    public static void onClone(
            PlayerEvent.Clone e) {
        CompoundTag old = e.getOriginal()
                .getPersistentData();
        if (old.contains(KEY))
            e.getEntity().getPersistentData()
                    .put(KEY, old.getList(KEY,
                                    Tag.TAG_STRING)
                            .copy());
    }

    // Gửi lại danh sách ở mọi chỗ client có
    // thể mất trạng thái.
    @SubscribeEvent
    public static void onLogin(
            PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            sync(p);
    }
    @SubscribeEvent
    public static void onRespawn(
            PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            sync(p);
    }
    @SubscribeEvent
    public static void onDimension(
            PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            sync(p);
    }
}
