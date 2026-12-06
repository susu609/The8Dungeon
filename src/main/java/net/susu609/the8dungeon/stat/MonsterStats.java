package net.susu609.the8dungeon.stat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;

import java.util.function.Supplier;

public enum MonsterStats {

    // EntityType, STR, DEX, CON, INT, SPD, CHA, LCK

    ZOMBIE(() -> EntityType.ZOMBIE, 7, 2, 5, 1, 3, 1, 3),
    SKELETON(() -> EntityType.SKELETON, 3, 8, 5, 3, 5, 1, 4),
    SPIDER(() -> EntityType.SPIDER, 4, 5, 4, 1, 8, 1, 5),
    CREEPER(() -> EntityType.CREEPER, 2, 2, 5, 2, 5, 1, 3),
    ENDERMAN(() -> EntityType.ENDERMAN, 9, 5, 10, 5, 9, 2, 5),

    // Variants without their own EntityType
    // (type = null): applied per mob via
    // applyTo().
    SKELETON_ARCHER(null, 3, 8, 5, 3, 5, 1, 4),
    SKELETON_MELEE(null, 5, 5, 6, 2, 5, 1, 4),
    // Dungeon-only variants: vanilla slimes,
    // creepers and spiders outside the
    // dungeon keep their per-type stats.
    // DEX/INT/CHA are not in the design
    // table: slimes use 1, creeper and
    // spider keep their per-type values.
    SLIME_LARGE(null, 5, 1, 6, 1, 2, 1, 1),
    SLIME_MEDIUM(null, 3, 1, 3, 1, 3, 1, 1),
    SLIME_SMALL(null, 1, 1, 1, 1, 4, 1, 1),
    DUNGEON_CREEPER(null, 8, 2, 4, 2, 3, 1, 2),
    DUNGEON_SPIDER(null, 4, 5, 4, 1, 6, 1, 3),
    // Own EntityType, only spawned in rooms.
    SMALL_SPIDER(
            ModEntitiesRegistry.SMALL_SPIDER, 2,
            5, 2, 1, 7, 1, 3),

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

    /**
     * Stats of a dungeon slime by its real
     * size (vanilla sizes 1, 2, 4).
     */
    public static MonsterStats slime(int size) {
        if (size >= 4) return SLIME_LARGE;
        return size >= 2 ? SLIME_MEDIUM
                : SLIME_SMALL;
    }

    private static void setBase(
            LivingEntity entity,
            Attribute attribute, double value) {
        AttributeInstance instance =
                entity.getAttribute(attribute);
        if (instance != null)
            instance.setBaseValue(value);
    }

    /**
     * Overrides the base stats of one mob (e
     * .g. a skeleton variant). Derived stats
     * (HP, mana, stamina)
     * are recomputed by DerivedStatHandler
     * when the mob joins the level.
     */
    public void applyTo(LivingEntity entity) {
        setBase(entity,
                ModAttributesRegistry.STR.get(),
                str);
        setBase(entity,
                ModAttributesRegistry.DEX.get(),
                dex);
        setBase(entity,
                ModAttributesRegistry.CON.get(),
                con);
        setBase(entity,
                ModAttributesRegistry.INT.get(),
                intel);
        setBase(entity,
                ModAttributesRegistry.SPD.get(),
                spd);
        setBase(entity,
                ModAttributesRegistry.CHA.get(),
                cha);
        setBase(entity,
                ModAttributesRegistry.LCK.get(),
                lck);
    }
}
