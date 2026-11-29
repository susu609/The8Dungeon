package net.susu609.the8dungeon.stat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;

import java.util.function.Supplier;

public enum MonsterStats {

    // EntityType, STR, DEX, CON, INT, SPD, CHA, LCK

    ZOMBIE(() -> EntityType.ZOMBIE, 7, 2, 5, 1, 3, 1, 3),
    SKELETON(() -> EntityType.SKELETON, 3, 8, 5, 3, 5, 1, 4),
    SPIDER(() -> EntityType.SPIDER, 4, 5, 4, 1, 8, 1, 5),
    CREEPER(() -> EntityType.CREEPER, 2, 2, 5, 2, 5, 1, 3),
    ENDERMAN(() -> EntityType.ENDERMAN, 9, 5, 10, 5, 9, 2, 5),

    GRAVE_KNIGHT(ModEntitiesRegistry.GRAVE_KNIGHT, 12, 4, 25, 3, 6, 2, 5),

    DEFAULT(null, 5, 5, 5, 5, 5, 5, 5);

    public final double str;
    public final double dex;
    public final double con;
    public final double intel;
    public final double spd;
    public final double cha;
    public final double lck;
    private final Supplier<? extends EntityType<? extends LivingEntity>> type;

    MonsterStats(
            Supplier<? extends EntityType<? extends LivingEntity>> type,
            double str, double dex, double con,
            double intel, double spd, double cha, double lck
    ) {
        this.type = type;
        this.str = str;
        this.dex = dex;
        this.con = con;
        this.intel = intel;
        this.spd = spd;
        this.cha = cha;
        this.lck = lck;
    }

    public static MonsterStats get(EntityType<?> type) {
        for (MonsterStats stats : values()) {
            if (stats.type != null && stats.type.get() == type) {
                return stats;
            }
        }

        return DEFAULT;
    }
}
