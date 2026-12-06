package net.susu609.the8dungeon.dungeon;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.mixin.MobAccessor;
import net.susu609.the8dungeon.stat.MonsterStats;
import net.susu609.the8dungeon.world.entity.GraveKnight;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Các loại quái có thể xuất hiện trong phòng dungeon.
 * type là Supplier: entity của mod (RegistryObject) chỉ lấy được SAU khi game đăng ký xong,
 * nên không được gọi .get() lúc enum khởi tạo; lambda chỉ chạy khi thật sự sinh quái.
 */
public enum RoomMob {
    ZOMBIE(() -> EntityType.ZOMBIE, null,
            null, "zombie"),
    SPIDER(() -> EntityType.SPIDER),
    SKELETON_ARCHER(() -> EntityType.SKELETON,
            () -> Items.BOW,
            MonsterStats.SKELETON_ARCHER,
            "skeleton"),
    SKELETON_MELEE(() -> EntityType.SKELETON,
            null,   // unarmed: fists only
            MonsterStats.SKELETON_MELEE,
            "skeleton"),
    ENDERMAN(() -> EntityType.ENDERMAN),
    GRAVE_KNIGHT(
            ModEntitiesRegistry.GRAVE_KNIGHT::get);

    /**
     * Remaining durability of generated
     * equipment, as a fraction of max.
     */
    public static final float MIN_DURABILITY =
            0.05F;
    public static final float MAX_DURABILITY =
            0.10F;
    /**
     * Vanilla treats a drop chance above 1
     * as "guaranteed": drops on any death
     * (no player kill needed) and skips the
     * death-time durability randomization.
     * Same value as Mob.setGuaranteedDrop.
     */
    private static final float GUARANTEED =
            2.0F;

    public final Supplier<EntityType<? extends Mob>> type;
    /**
     * Main-hand item, or null to keep the
     * mob empty-handed.
     */
    private final @Nullable Supplier<Item>
            mainHand;
    /**
     * Stat override for variants sharing one
     * EntityType, or null to keep the
     * per-type stats.
     */
    private final @Nullable MonsterStats stats;
    /**
     * Intrinsic loot table under
     * entities/dungeon/, or null to keep the
     * vanilla table (already intrinsic only).
     */
    private final @Nullable String lootTable;

    RoomMob(Supplier<EntityType<? extends Mob>> type) {
        this(type, null, null, null);
    }

    RoomMob(Supplier<EntityType<? extends Mob>> type,
            @Nullable Supplier<Item> mainHand,
            @Nullable MonsterStats stats,
            @Nullable String lootTable) {
        this.type = type;
        this.mainHand = mainHand;
        this.stats = stats;
        this.lootTable = lootTable;
    }

    /**
     * Puts a new, badly worn copy of item in
     * slot. Only for generation: the stack
     * and its damage are saved with the
     * entity, so nothing rerolls later.
     */
    public static void wear(Mob mob,
                            EquipmentSlot slot,
                            Item item) {
        ItemStack stack = new ItemStack(item);
        wornOut(stack, mob.getRandom());
        mob.setItemSlot(slot, stack);
    }

    /**
     * Leaves MIN..MAX_DURABILITY of max
     * durability (at least 1 point).
     */
    public static void wornOut(ItemStack stack,
                               RandomSource r) {
        if (!stack.isDamageableItem()) return;
        int max = stack.getMaxDamage();
        float pct =
                MIN_DURABILITY + r.nextFloat()
                        * (MAX_DURABILITY -
                        MIN_DURABILITY);
        int left = Math.min(max,
                Math.max(1,
                        Math.round(max * pct)));
        stack.setDamageValue(max - left);
    }

    /**
     * Gives the variant its weapon and stats
     * . Call after create() and before
     * addFreshEntity().
     * Skeletons pick their goal from the
     * held item: a bow means ranged,
     * anything else means melee.
     */
    public void equip(Mob mob) {
        if (mainHand != null)
            wear(mob, EquipmentSlot.MAINHAND,
                    mainHand.get());
        if (mob instanceof GraveKnight knight)
            knight.equipGear();
        // Ownership loot: whatever the mob
        // holds at death drops as-is. Empty
        // slots too, so a later pickup or
        // swap also drops its real stack.
        for (EquipmentSlot s :
                EquipmentSlot.values())
            mob.setDropChance(s, GUARANTEED);
        if (lootTable != null)
            ((MobAccessor) mob)
                    .susu609$setLootTable(
                            ResourceLocation
                                    .fromNamespaceAndPath(
                                            Susu609Mod.MODID,
                                            "entities/dungeon/"
                                                    +
                                                    lootTable));
        if (stats != null) stats.applyTo(mob);
    }
}
