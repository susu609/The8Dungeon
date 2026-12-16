package net.susu609.the8dungeon.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.network.ClientboundRuneListPacket;

import java.util.*;

/**
 * Rune người chơi sở hữu (không nằm trong
 * inventory). Lưu trong player
 * .getPersistentData()["susu609:runes"].
 * Mọi thay đổi đi qua add/remove ->
 * RuneEffects.refresh -> sync, nên dữ liệu
 * và modifier luôn khớp.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class PlayerRunes {
    private static final String KEY =
            Susu609Mod.MODID + ":runes";

    /**
     * Số bản sao tối đa của một Rune. Hiện
     * mọi Rune = 1; sau này đọc từ
     * RuneDefinition nếu có Rune cộng dồn.
     */
    public static int maxCopies(
            RuneDefinition d) {
        return 1;
    }

    private PlayerRunes() {
    }

    // ---- Co-op pickup cooldown ----------

    /** Co-op: ticks between two successful
     * Rune pickups of one player. */
    public static final int COOP_COOLDOWN_TICKS =
            200;
    /** Absolute Overworld game time at which
     * the player may pick the next Rune.
     * Absolute time -> survives reconnect,
     * dimension change and death (Clone). */
    private static final String READY_AT =
            Susu609Mod.MODID + ":rune_ready_at";

    /** Overworld game time: one clock for
     * every dimension, saved with the world,
     * not changed by /time set. */
    private static long now(ServerPlayer p) {
        return p.server.overworld()
                .getGameTime();
    }

    /** Ticks left before the next pickup;
     * 0 = allowed. Clamped to the cooldown
     * length in case the stored value is
     * from another world. */
    public static int cooldownLeft(
            ServerPlayer p) {
        long left = p.getPersistentData()
                .getLong(READY_AT) - now(p);
        return (int) Math.max(0, Math.min(left,
                COOP_COOLDOWN_TICKS));
    }

    /** Only called after a SUCCESSFUL Co-op
     * pickup. */
    public static void startCooldown(
            ServerPlayer p) {
        p.getPersistentData().putLong(READY_AT,
                now(p) + COOP_COOLDOWN_TICKS);
    }

    /**
     * Co-op = at least one OTHER player is
     * currently inside the dungeon too.
     * The repo has no party/participant list
     * and only one dungeon per world, so
     * "participant" = DungeonView.isPlaying
     * (survival/adventure player standing in
     * a dungeon room). Players elsewhere on
     * the server do not count.
     */
    public static boolean isCoop(ServerPlayer p) {
        if (!DungeonView.isPlaying(p))
            return false;
        for (ServerPlayer o : p.server
                .getPlayerList().getPlayers())
            if (o != p && DungeonView.isPlaying(o))
                return true;
        return false;
    }

    /** Same checks as add() without changing
     * anything. */
    public static AddResult check(Player p,
                                  String runeId) {
        RuneDefinition d =
                RuneRegistry.get(runeId);
        if (d == null) return AddResult.INVALID;
        return Collections.frequency(get(p),
                runeId) >= maxCopies(d)
                ? AddResult.DUPLICATE
                : AddResult.ADDED;
    }

    /**
     * Danh sách id thô trong NBT (kể cả id lạ).
     */
    public static List<String> get(Player p) {
        List<String> out = new ArrayList<>();
        for (Tag t : p.getPersistentData()
                .getList(KEY, Tag.TAG_STRING))
            out.add(t.getAsString());
        return out;
    }

    /**
     * Rune hợp lệ đang có hiệu lực (bỏ id
     * lạ, cắt bản sao vượt maxCopies).
     */
    public static List<RuneDefinition> owned(
            Player p) {
        List<RuneDefinition> out =
                new ArrayList<>();
        Map<String, Integer> count =
                new HashMap<>();
        for (String id : get(p)) {
            RuneDefinition d =
                    RuneRegistry.get(id);
            if (d != null && count.merge(id, 1,
                    Integer::sum) <= maxCopies(d)) out.add(d);
        }
        return out;
    }

    public static AddResult add(ServerPlayer p,
                                String runeId) {
        AddResult r = check(p, runeId);
        if (r != AddResult.ADDED) return r;
        ListTag list =
                p.getPersistentData().getList(KEY, Tag.TAG_STRING);
        list.add(StringTag.valueOf(runeId));
        p.getPersistentData().put(KEY, list);
        RuneEffects.refresh(p);
        sync(p);
        return AddResult.ADDED;
    }

    /**
     * Xoá MỘT bản sao. Trả về false nếu
     * không có.
     */
    public static boolean remove(ServerPlayer p,
                                 String runeId) {
        List<String> ids =
                new ArrayList<>(get(p));
        if (!ids.remove(runeId)) return false;
        write(p, ids);
        RuneEffects.resetRuneStacks(p, runeId);
        RuneEffects.refresh(p);
        sync(p);
        return true;
    }

    /**
     * Dọn NBT cũ: bỏ bản sao vượt maxCopies
     * (giữ id lạ, có thể do đổi tên Rune).
     */
    static void normalize(Player p) {
        List<String> ids = get(p), keep =
                new ArrayList<>();
        Map<String, Integer> count =
                new HashMap<>();
        for (String id : ids) {
            RuneDefinition d =
                    RuneRegistry.get(id);
            if (d == null || count.merge(id, 1,
                    Integer::sum) <=
                    maxCopies(d)) keep.add(id);
        }
        if (keep.size() != ids.size())
            write(p, keep);
    }

    private static void write(Player p,
                              List<String> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(
                StringTag.valueOf(id)));
        p.getPersistentData().put(KEY, list);
    }

    public static void sync(ServerPlayer p) {
        List<String> ids = new ArrayList<>();
        owned(p).forEach(d -> ids.add(d.id()));
        Susu609Mod.PACKET_HANDLER.send(
                PacketDistributor.PLAYER.with(
                        () -> p),
                new ClientboundRuneListPacket(
                        ids));
    }

    // persistentData KHÔNG tự giữ khi chết
    // -> copy sang người chơi mới. Chưa có
    // luật "chết mất Rune" nên giữ.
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
        if (old.contains(READY_AT))
            e.getEntity().getPersistentData()
                    .putLong(READY_AT,
                            old.getLong(READY_AT));
    }

    // HIGH: dọn NBT trước khi RuneEffects
    // .refresh (NORMAL) chạy.
    @SubscribeEvent(
            priority = EventPriority.HIGH)
    public static void onLogin(
            PlayerEvent.PlayerLoggedInEvent e) {
        normalize(e.getEntity());
    }

    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onLoginSync(
            PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            sync(p);
    }

    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onRespawn(
            PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            sync(p);
    }

    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onDimension(
            PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }

    public enum AddResult {
        ADDED, DUPLICATE, INVALID
    }
}
