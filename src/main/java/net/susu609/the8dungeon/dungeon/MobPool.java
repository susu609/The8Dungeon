package net.susu609.the8dungeon.dungeon;

import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;

import java.util.ArrayList;
import java.util.List;

import static net.susu609.the8dungeon.dungeon.RoomMob.*;

public enum MobPool {
    // tier 0: near the entrance, small groups
    ONE_ZOMBIE(0, ZOMBIE),
    TWO_ZOMBIES(0, ZOMBIE, ZOMBIE),
    ONE_SKELETON_ARCHER(0, SKELETON_ARCHER),
    ONE_SKELETON_MELEE(0, SKELETON_MELEE),
    ONE_SPIDER(0, SPIDER),
    TWO_SMALL_SPIDERS(0, SPIDER_SMALL,
            SPIDER_SMALL),
    // tier 1: mixed groups
    THREE_ZOMBIES(1, ZOMBIE, ZOMBIE, ZOMBIE),
    TWO_ZOMBIES_ONE_ARCHER(1, ZOMBIE, ZOMBIE,
            SKELETON_ARCHER),
    TWO_ZOMBIES_ONE_SKELETON_MELEE(1, ZOMBIE,
            ZOMBIE, SKELETON_MELEE),
    TWO_SKELETON_ARCHERS(1, SKELETON_ARCHER,
            SKELETON_ARCHER),
    TWO_SKELETON_MELEE(1, SKELETON_MELEE,
            SKELETON_MELEE),
    // a size-4 slime splits into 2-4 size 2,
    // each into 2-4 size 1: count it as a
    // whole group on its own
    ONE_SLIME(1, SLIME),
    ONE_CREEPER_TWO_ZOMBIES(1, CREEPER,
            ZOMBIE, ZOMBIE),
    FOUR_SMALL_SPIDERS(1, SPIDER_SMALL,
            SPIDER_SMALL, SPIDER_SMALL,
            SPIDER_SMALL),
    ONE_SPIDER_TWO_SMALL(1, SPIDER,
            SPIDER_SMALL, SPIDER_SMALL),
    // tier 2: deep rooms, larger groups
    FOUR_ZOMBIES(2, ZOMBIE, ZOMBIE, ZOMBIE, ZOMBIE),
    THREE_ZOMBIES_ONE_ARCHER(2, ZOMBIE, ZOMBIE,
            ZOMBIE, SKELETON_ARCHER),
    TWO_ZOMBIES_TWO_ARCHERS(2, ZOMBIE, ZOMBIE,
            SKELETON_ARCHER, SKELETON_ARCHER),
    TWO_SKELETON_MELEE_TWO_ARCHERS(2,
            SKELETON_MELEE, SKELETON_MELEE,
            SKELETON_ARCHER, SKELETON_ARCHER),
    ONE_SLIME_TWO_ZOMBIES(2, SLIME, ZOMBIE,
            ZOMBIE),
    ONE_CREEPER_TWO_ARCHERS(2, CREEPER,
            SKELETON_ARCHER, SKELETON_ARCHER),
    TWO_SPIDERS_TWO_SMALL(2, SPIDER, SPIDER,
            SPIDER_SMALL, SPIDER_SMALL),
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
     * Pool của phòng thường: các dòng bên
     * trên giữ nguyên, không phải ghi Role
     * .NORMAL.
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