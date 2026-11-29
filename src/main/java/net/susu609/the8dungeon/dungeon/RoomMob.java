package net.susu609.the8dungeon.dungeon;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;

import java.util.function.Supplier;

/**
 * Các loại quái có thể xuất hiện trong phòng dungeon.
 * type là Supplier: entity của mod (RegistryObject) chỉ lấy được SAU khi game đăng ký xong,
 * nên không được gọi .get() lúc enum khởi tạo; lambda chỉ chạy khi thật sự sinh quái.
 */
public enum RoomMob {
    ZOMBIE(() -> EntityType.ZOMBIE),
    SPIDER(() -> EntityType.SPIDER),
    SKELETON(() -> EntityType.SKELETON),
    ENDERMAN(() -> EntityType.ENDERMAN),
    GRAVE_KNIGHT(() -> ModEntitiesRegistry.GRAVE_KNIGHT.get());

    public final Supplier<EntityType<? extends Mob>> type;

    RoomMob(Supplier<EntityType<? extends Mob>> type) {
        this.type = type;
    }
}
