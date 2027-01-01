package net.susu609.the8dungeon.dungeon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * data/susu609_boss_reward.dat: how far the
 * scene after the boss has come, so that
 * leaving the game in
 * the middle of it loses nothing. Cleared
 * with every new dungeon.
 */
public final class BossRewardData
        extends SavedData {
    private static final String NAME =
            "susu609_boss_reward";
    private static final int NO_ROOM = -1;
    private final List<String> relics =
            new ArrayList<>();
    private final Set<UUID> takers =
            new HashSet<>();
    private int room = NO_ROOM;
    private int ticks;
    /**
     * Living players when the boss died:
     * once that many have chosen, the rest
     * is taken away.
     */
    private int party;
    private int shown;
    private boolean exitOpen;

    public static BossRewardData get(
            ServerLevel level) {
        return level.getServer().overworld()
                .getDataStorage()
                .computeIfAbsent(
                        BossRewardData::load,
                        BossRewardData::new,
                        NAME);
    }

    public static BossRewardData load(
            CompoundTag tag) {
        BossRewardData data =
                new BossRewardData();
        data.room = tag.contains("room") ?
                tag.getInt("room") : NO_ROOM;
        data.ticks = tag.getInt("ticks");
        data.party = tag.getInt("party");
        data.shown = tag.getInt("shown");
        data.exitOpen =
                tag.getBoolean("exit_open");
        for (Tag relic : tag.getList("relics",
                Tag.TAG_STRING))
            data.relics.add(
                    relic.getAsString());
        for (Tag taker : tag.getList("takers",
                Tag.TAG_STRING))
            data.takers.add(UUID.fromString(
                    taker.getAsString()));
        return data;
    }

    @Override
    public @NotNull CompoundTag save(
            CompoundTag tag) {
        tag.putInt("room", room);
        tag.putInt("ticks", ticks);
        tag.putInt("party", party);
        tag.putInt("shown", shown);
        tag.putBoolean("exit_open", exitOpen);
        ListTag relicTags = new ListTag();
        relics.forEach(id -> relicTags.add(
                StringTag.valueOf(id)));
        tag.put("relics", relicTags);
        ListTag takerTags = new ListTag();
        takers.forEach(id -> takerTags.add(
                StringTag.valueOf(
                        id.toString())));
        tag.put("takers", takerTags);
        return tag;
    }

    public void begin(int roomId, int players,
                      List<String> relicIds) {
        clear();
        room = roomId;
        party = players;
        relics.addAll(relicIds);
    }

    public void clear() {
        room = NO_ROOM;
        ticks = party = shown = 0;
        exitOpen = false;
        relics.clear();
        takers.clear();
        setDirty();
    }

    /**
     * The boss is down.
     */
    public boolean started() {
        return room != NO_ROOM;
    }

    public int room() {
        return room;
    }

    public List<String> relics() {
        return List.copyOf(relics);
    }

    int nextTick() {
        setDirty();
        return ++ticks;
    }

    /**
     * Pedestals that have appeared.
     */
    public int shown() {
        return shown;
    }

    void showNext() {
        shown++;
        setDirty();
    }

    public boolean exitOpen() {
        return exitOpen;
    }

    void openExit() {
        exitOpen = true;
        setDirty();
    }

    public boolean hasTaken(UUID player) {
        return takers.contains(player);
    }

    void take(UUID player) {
        takers.add(player);
        setDirty();
    }

    boolean everyoneHasTaken() {
        return takers.size() >= party;
    }
}
