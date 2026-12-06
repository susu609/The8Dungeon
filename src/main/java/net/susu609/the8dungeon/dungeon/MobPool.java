package net.susu609.the8dungeon.dungeon;

import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;

import java.util.ArrayList;
import java.util.List;

import static net.susu609.the8dungeon.dungeon.RoomMob.*;

public enum MobPool {
    // tier 0: near the entrance, small groups
    ONE_ZOMBIE(0, ZOMBIE),
    TWO_ZOMBIES(0, ZOMBIE, ZOMBIE),
    ONE_SKELETON_MELEE(0, SKELETON_MELEE),
    // tier 1: mixed groups
    THREE_ZOMBIES(1, ZOMBIE, ZOMBIE, ZOMBIE),
    TWO_ZOMBIES_ONE_SKELETON_MELEE(1, ZOMBIE,
            ZOMBIE, SKELETON_MELEE),
    TWO_SKELETON_MELEE(1, SKELETON_MELEE,
            SKELETON_MELEE),
    // tier 2: deep rooms, larger groups.
    // Archers only spawn from this tier.
    ONE_SKELETON_ARCHER(2, SKELETON_ARCHER),
    TWO_ZOMBIES_ONE_ARCHER(2, ZOMBIE, ZOMBIE,
            SKELETON_ARCHER),
    TWO_SKELETON_ARCHERS(2, SKELETON_ARCHER,
            SKELETON_ARCHER),
    FOUR_ZOMBIES(2, ZOMBIE, ZOMBIE, ZOMBIE, ZOMBIE),
    THREE_ZOMBIES_ONE_ARCHER(2, ZOMBIE, ZOMBIE,
            ZOMBIE, SKELETON_ARCHER),
    TWO_ZOMBIES_TWO_ARCHERS(2, ZOMBIE, ZOMBIE,
            SKELETON_ARCHER, SKELETON_ARCHER),
    TWO_SKELETON_MELEE_TWO_ARCHERS(2,
            SKELETON_MELEE, SKELETON_MELEE,
            SKELETON_ARCHER, SKELETON_ARCHER),
    // elite: phòng ELITE, 1 con đứng giữa phòng
    ELITE_ENDERMAN(Role.ELITE, 0, ENDERMAN),
    // boss: phòng BOSS, 1 con đứng giữa phòng
    BOSS_GRAVE_KNIGHT(Role.BOSS, 0, GRAVE_KNIGHT);

    public final Role role;
    public final int tier;
    public final RoomMob[] mobs;

    MobPool(Role role, int tier, RoomMob... mobs) {
        this.role = role;
        this.tier = tier;
        this.mobs = mobs;
    }

    /**
     * Pool của phòng thường: 9 dòng bên trên giữ nguyên, không phải ghi Role.NORMAL.
     */
    MobPool(int tier, RoomMob... mobs) {
        this(Role.NORMAL, tier, mobs);
    }

    /**
     * Các pool hợp với vai trò phòng và độ sâu (tier). Rỗng nếu vai trò đó không có quái.
     */
    public static List<MobPool> of(Role role, int tier) {
        List<MobPool> out = new ArrayList<>();
        for (MobPool p : values()) if (p.role == role && p.tier == tier) out.add(p);
        return out;
    }
}