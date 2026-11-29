package net.susu609.the8dungeon.dungeon;

import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;

import java.util.ArrayList;
import java.util.List;

import static net.susu609.the8dungeon.dungeon.RoomMob.*;

public enum MobPool {
    // tier 0: gần cửa vào, đơn lẻ
    ONE_ZOMBIE(0, ZOMBIE),
    TWO_ZOMBIES(0, ZOMBIE, ZOMBIE),
    ONE_SKELETON(0, SKELETON),
    // tier 1: bắt đầu phối hợp
    THREE_ZOMBIES(1, ZOMBIE, ZOMBIE, ZOMBIE),
    TWO_ZOMBIES_ONE_SKELETON(1, ZOMBIE, ZOMBIE, SKELETON),
    TWO_SKELETONS(1, SKELETON, SKELETON),
    // tier 2: sâu, đông
    FOUR_ZOMBIES(2, ZOMBIE, ZOMBIE, ZOMBIE, ZOMBIE),
    THREE_ZOMBIES_ONE_SKELETON(2, ZOMBIE, ZOMBIE, ZOMBIE, SKELETON),
    TWO_ZOMBIES_TWO_SKELETONS(2, ZOMBIE, ZOMBIE, SKELETON, SKELETON),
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