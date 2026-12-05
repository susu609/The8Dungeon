package net.susu609.the8dungeon.dungeon;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.stat.MonsterStats;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Các loại quái có thể xuất hiện trong phòng dungeon.
 * type là Supplier: entity của mod (RegistryObject) chỉ lấy được SAU khi game đăng ký xong,
 * nên không được gọi .get() lúc enum khởi tạo; lambda chỉ chạy khi thật sự sinh quái.
 */
public enum RoomMob {
    ZOMBIE(() -> EntityType.ZOMBIE),
    SPIDER(() -> EntityType.SPIDER),
    SKELETON_ARCHER(() -> EntityType.SKELETON,
            () -> Items.BOW,
            MonsterStats.SKELETON_ARCHER),
    SKELETON_MELEE(() -> EntityType.SKELETON,
            () -> Items.STONE_SWORD,
            MonsterStats.SKELETON_MELEE),
    ENDERMAN(() -> EntityType.ENDERMAN),
    GRAVE_KNIGHT(() -> ModEntitiesRegistry.GRAVE_KNIGHT.get());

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

    RoomMob(Supplier<EntityType<? extends Mob>> type) {
        this(type, null, null);
    }

    RoomMob(Supplier<EntityType<? extends Mob>> type,
            @Nullable Supplier<Item> mainHand,
            @Nullable MonsterStats stats) {
        this.type = type;
        this.mainHand = mainHand;
        this.stats = stats;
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
        if (mainHand != null) {
            mob.setItemSlot(
                    EquipmentSlot.MAINHAND,
                    new ItemStack(
                            mainHand.get()));
            mob.setDropChance(
                    EquipmentSlot.MAINHAND,
                    0F);   // no free weapons
            // from room mobs
        }
        if (stats != null) stats.applyTo(mob);
    }
}
