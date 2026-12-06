package net.susu609.the8dungeon.dungeon;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Tag gắn lên quái để biết nó thuộc phòng nào: "room_<id>".
 * Tag được lưu cùng entity trong NBT nên thoát game rồi vào lại vẫn còn.
 * Mọi nơi cần đọc hoặc ghi tag phòng đều đi qua lớp này, không tự ghép chuỗi.
 */
public final class RoomTag {

    private static final String PREFIX = "room_";

    private RoomTag() {
    }

    /**
     * Tag của phòng, dùng khi sinh quái và khi tìm quái của phòng.
     */
    public static String of(DungeonLayout.Room room) {
        return of(room.id());
    }

    /**
     * Tag of a room id, e.g. to pass a
     * parent's room on to a split slime.
     */
    public static String of(int roomId) {
        return PREFIX + roomId;
    }

    /**
     * "room_12" → 12; null nếu entity không có tag phòng.
     */
    public static @Nullable Integer roomIdOf(Entity entity) {
        for (String tag : entity.getTags()) {
            if (!tag.startsWith(PREFIX)) continue;
            try {
                return Integer.parseInt(tag.substring(PREFIX.length()));
            } catch (NumberFormatException ignored) {
                // tag trùng tiền tố nhưng không phải số: bỏ qua
            }
        }
        return null;
    }

    public static boolean isRoomMob(Entity entity) {
        return roomIdOf(entity) != null;
    }
}
