package net.susu609.the8dungeon.dungeon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.susu609.the8dungeon.Susu609Mod;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Lưu seed của dungeon đã dựng vào world (file data/susu609_dungeon.dat).
 * Chỉ cần seed: cùng seed + cùng DungeonParams.DEFAULT luôn sinh lại đúng layout cũ.
 */
public final class DungeonSavedData extends SavedData {

    private static final String NAME = "susu609_dungeon";
    /** Order used by saves that stored numbers; never change it. */
    private static final RoomState[] LEGACY_STATES = {
            RoomState.HIDDEN, RoomState.SEEN, RoomState.COMBAT, RoomState.CLEARED};
    private final Map<Integer, RoomState> states = new HashMap<>();
    /**
     * Room clear reward lifecycle: absent =
     * not resolved, in rewardPending =
     * selected but not spawned yet, in
     * rewardDone = finished (EMPTY too).
     */
    private final java.util.Set<Integer>
            rewardDone =
            new java.util.HashSet<>();
    private final Map<Integer,
            RoomRewards.Pending> rewardPending =
            new HashMap<>();
    private boolean present;
    private long seed;
    private int floor = 1;
    /** DungeonLayout.VERSION the blocks of this world were built with. */
    private int layoutVersion = DungeonLayout.VERSION;
    /** The whole party died; stays true until a new dungeon is built. */
    private boolean runOver;
    /** Death message of the last player, kept for the run over screen after a reload. */
    private Component runOverCause = CommonComponents.EMPTY;
    /**
     * The run ended by leaving through the
     * exit, not by dying.
     */
    private boolean won;
    /**
     * Overworld game time at the start of
     * the run.
     */
    private long startedAt;
    /**
     * Length of a won run in ticks.
     */
    private int runTicks;
    /**
     * Room mobs that died during the run.
     */
    private int kills;

    public DungeonSavedData() {
    }

    // Dữ liệu dùng chung cho cả server, luôn đặt ở Overworld.
    public static DungeonSavedData get(ServerLevel anyLevel) {
        return anyLevel.getServer().overworld().getDataStorage().computeIfAbsent(DungeonSavedData::load, DungeonSavedData::new, NAME);
    }

    public static DungeonSavedData load(CompoundTag tag) {
        DungeonSavedData data = new DungeonSavedData();
        data.present = tag.getBoolean("present");
        data.seed = tag.getLong("seed");
        // Legacy saves have no floor key and belong to Floor 1.
        data.floor = Math.max(1, tag.getInt("floor"));
        // Saves from before this key were built with version 1.
        data.layoutVersion = tag.contains("layout_version") ? tag.getInt("layout_version") : 1;
        // Missing in older saves: getBoolean returns false, so their run continues.
        data.runOver = tag.getBoolean("run_over");
        Component cause = tag.contains("run_over_cause")
                ? Component.Serializer.fromJson(tag.getString("run_over_cause")) : null;
        if (cause != null)
            data.runOverCause = cause;
        data.won = tag.getBoolean("won");
        data.startedAt =
                tag.getLong("started_at");
        data.runTicks = tag.getInt("run_ticks");
        data.kills = tag.getInt("kills");
        loadLegacyStates(data, tag);
        loadStates(data, tag.getCompound("rooms"));
        for (int id : tag.getIntArray(
                "reward_done"))
            data.rewardDone.add(id);
        // Migration: rooms that already had
        // the old bonus chest roll count as
        // rewarded (no second chest).
        for (int id : tag.getIntArray(
                "bonus_rooms"))
            data.rewardDone.add(id);
        net.minecraft.nbt.ListTag pend =
                tag.getList("reward_pending",
                        net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < pend.size(); i++) {
            CompoundTag t = pend.getCompound(i);
            RoomRewards.Pending p =
                    RoomRewards.Pending.load(t);
            if (p != null && !data.rewardDone
                    .contains(t.getInt("room")))
                data.rewardPending.put(
                        t.getInt("room"), p);
        }
        return data;
    }

    private static void loadLegacyStates(DungeonSavedData data, CompoundTag tag) {
        int[] ids = tag.getIntArray("room_ids");
        int[] states = tag.getIntArray("room_states");
        for (int i = 0; i < Math.min(ids.length, states.length); i++)
            if (states[i] >= 0 && states[i] < LEGACY_STATES.length)
                data.states.put(ids[i], LEGACY_STATES[states[i]]);
    }

    /** One bad entry is skipped: a failed load would make the game rebuild the dungeon. */
    private static void loadStates(DungeonSavedData data, CompoundTag rooms) {
        for (String id : rooms.getAllKeys()) {
            try {
                data.states.put(Integer.parseInt(id), RoomState.valueOf(rooms.getString(id)));
            } catch (IllegalArgumentException e) {
                Susu609Mod.LOGGER.warn("Skipped unknown state {} of room {}", rooms.getString(id), id);
            }
        }
    }

    public RoomState state(int roomId) {
        return states.getOrDefault(roomId, RoomState.HIDDEN);
    }

    public void setState(int roomId, RoomState s) {
        if (states.put(roomId, s) != s) setDirty();   // chỉ ghi khi thật sự đổi
    }

    public void set(long seed) {
        set(seed, 1);
    }

    /** Replace the shared floor state only after the new layout has been built. */
    public void set(long seed, int floor) {
        if (floor < 1) throw new IllegalArgumentException("Floor must be positive");
        this.floor = floor;
        this.layoutVersion = DungeonLayout.VERSION;
        this.present = true;
        this.seed = seed;
        this.runOver = false;
        this.runOverCause =
                CommonComponents.EMPTY;
        this.won = false;
        this.startedAt = 0;
        this.runTicks = this.kills = 0;
        states.clear();
        rewardDone.clear();
        rewardPending.clear();
        setDirty();   // báo Minecraft ghi xuống đĩa lần lưu tới
    }

    public boolean present() {
        return present;
    }

    /** True when the seed no longer describes the blocks of this world. */
    public boolean outdated() {
        return present && layoutVersion != DungeonLayout.VERSION;
    }

    /** A dungeon exists and its layout can be trusted. */
    public boolean playable() {
        return present && !outdated();
    }

    public int floor() {
        return floor;
    }

    public boolean runOver() {
        return runOver;
    }

    public Component runOverCause() {
        return runOverCause;
    }

    /** Idempotent: only the first call is stored. */
    public void endRun(Component cause) {
        if (runOver) return;
        runOver = true;
        runOverCause = cause;
        setDirty();
    }

    public void startClock(long gameTime) {
        startedAt = gameTime;
        setDirty();
    }

    /**
     * Idempotent, and never turns a lost run
     * into a won one.
     */
    public void winRun(long gameTime) {
        if (runOver) return;
        endRun(CommonComponents.EMPTY);
        won = true;
        runTicks = (int) Math.max(0,
                gameTime - startedAt);
    }

    public boolean won() {
        return won;
    }

    public int runTicks() {
        return runTicks;
    }

    public void countKill() {
        if (runOver) return;
        kills++;
        setDirty();
    }

    public int kills() {
        return kills;
    }

    public long seed() {
        return seed;
    }

    public boolean rewardDone(int roomId) {
        return rewardDone.contains(roomId);
    }

    public @org.jetbrains.annotations.Nullable
    RoomRewards.Pending rewardPending(
            int roomId) {
        return rewardPending.get(roomId);
    }

    public boolean hasPendingRewards() {
        return !rewardPending.isEmpty();
    }

    /**
     * Stores the selected reward before any
     * spawn attempt; ignored once resolved.
     */
    public void setRewardPending(int roomId,
                                 RoomRewards.Pending p) {
        if (rewardDone.contains(roomId) ||
                rewardPending.containsKey(
                        roomId))
            return;
        rewardPending.put(roomId, p);
        setDirty();
    }

    public void completeReward(int roomId) {
        rewardPending.remove(roomId);
        if (rewardDone.add(roomId)) setDirty();
    }

    public int[] knownRooms() {
        return states.entrySet().stream().filter(e -> e.getValue() == RoomState.CLEARED || e.getValue() == RoomState.COMBAT).mapToInt(Map.Entry::getKey).toArray();
    }

    @Override
    public @NotNull CompoundTag save(CompoundTag tag) {
        tag.putBoolean("present", present);
        tag.putLong("seed", seed);
        tag.putInt("floor", floor);
        tag.putInt("layout_version", layoutVersion);
        tag.putBoolean("run_over", runOver);
        if (runOver) tag.putString("run_over_cause",
                Component.Serializer.toJson(
                        runOverCause));
        tag.putBoolean("won", won);
        tag.putLong("started_at", startedAt);
        tag.putInt("run_ticks", runTicks);
        tag.putInt("kills", kills);
        CompoundTag rooms = new CompoundTag();
        states.forEach((id, state) -> rooms.putString(String.valueOf(id), state.name()));
        tag.put("rooms", rooms);
        tag.putIntArray("reward_done",
                rewardDone.stream()
                        .mapToInt(Integer::intValue).toArray());
        net.minecraft.nbt.ListTag pend =
                new net.minecraft.nbt.ListTag();
        rewardPending.forEach((id, p) -> {
            CompoundTag t = p.save();
            t.putInt("room", id);
            pend.add(t);
        });
        tag.put("reward_pending", pend);
        return tag;
    }

}
