package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;
import net.susu609.the8dungeon.dungeon.RoomState;

/** Saved worlds must stay readable, and a changed layout must be noticed. */
@GameTestHolder(Susu609Mod.MODID)
@PrefixGameTestTemplate(false)
public class LayoutVersionGameTests {
    /** Layouts of VERSION. After a wanted change: raise VERSION, then put the new number here. */
    private static final int FINGERPRINT =
            1627710016;

    @GameTest(template = "empty")
    public static void changedLayoutNeedsNewVersion(GameTestHelper h) {
        int hash = 1;
        for (int floor = 1; floor <= 2; floor++)
            for (long seed = 0; seed < 64; seed++)
                hash = 31 * hash + DungeonFloorGameTests.signature(
                        DungeonLayout.generate(seed, floor)).hashCode();
        h.assertTrue(hash == FINGERPRINT,
                "Layouts changed: raise DungeonLayout.VERSION and set FINGERPRINT to " + hash);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void outdatedWorldIsNotPlayable(GameTestHelper h) {
        CompoundTag tag = builtDungeon().save(new CompoundTag());
        h.assertTrue(DungeonSavedData.load(tag).playable(), "Current world must be playable");
        tag.putInt("layout_version", DungeonLayout.VERSION + 1);
        DungeonSavedData other = DungeonSavedData.load(tag);
        h.assertTrue(other.present() && other.outdated() && !other.playable(),
                "Other layout version must turn the dungeon off but keep the world");
        h.assertTrue(DungeonSavedData.load(other.save(new CompoundTag())).outdated(),
                "Saving must not hide the old version");
        other.set(7L);
        h.assertTrue(other.playable(), "A rebuilt dungeon must be playable");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void roomStatesAreSavedByName(GameTestHelper h) {
        CompoundTag tag = builtDungeon().save(new CompoundTag());
        tag.getCompound("rooms").putString("5", "NOT_A_STATE");
        DungeonSavedData loaded = DungeonSavedData.load(tag);
        h.assertTrue(loaded.state(3) == RoomState.CLEARED
                        && loaded.state(4) == RoomState.COMBAT
                        && loaded.state(5) == RoomState.HIDDEN,
                "Names must load, and an unknown one must be skipped");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void olderNumberStatesStillLoad(GameTestHelper h) {
        CompoundTag tag = builtDungeon().save(new CompoundTag());
        tag.remove("rooms");
        tag.remove("layout_version");
        tag.putIntArray("room_ids", new int[]{3, 4, 5});
        tag.putIntArray("room_states", new int[]{3, 2, 99});
        DungeonSavedData loaded = DungeonSavedData.load(tag);
        h.assertTrue(loaded.state(3) == RoomState.CLEARED
                        && loaded.state(4) == RoomState.COMBAT
                        && loaded.state(5) == RoomState.HIDDEN,
                "Room states of older saves changed");
        h.assertTrue(loaded.outdated() == (DungeonLayout.VERSION != 1),
                "Saves without a version were built with version 1");
        h.succeed();
    }

    private static DungeonSavedData builtDungeon() {
        DungeonSavedData data = new DungeonSavedData();
        data.set(42L);
        data.setState(3, RoomState.CLEARED);
        data.setState(4, RoomState.COMBAT);
        return data;
    }
}
