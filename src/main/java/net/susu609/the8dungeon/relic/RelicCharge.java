package net.susu609.the8dungeon.relic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Charge of the Relics that refill by clearing rooms.
 * <p>
 * Stored on the stack as the rooms still missing; no tag means fully charged, so a new Relic is ready.
 */
public final class RelicCharge {
    private static final String TAG = "RoomsLeft";

    private RelicCharge() {
    }

    public static int roomsLeft(ItemStack stack) {
        if (!(stack.getItem() instanceof RelicItem relic) || !stack.hasTag()) return 0;
        return Math.min(relic.rooms(), stack.getOrCreateTag().getInt(TAG));
    }

    /** Just used: every room is missing again. */
    static void empty(ItemStack stack) {
        if (stack.getItem() instanceof RelicItem relic && relic.rooms() > 0)
            stack.getOrCreateTag().putInt(TAG, relic.rooms());
    }

    /**
     * Called by RoomCombat for each player
     * in the cleared room: every Relic
     * carried gains one room.
     */
    public static void onRoomClear(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot <
                inventory.getContainerSize();
             slot++)
            addRoom(inventory.getItem(slot));
    }

    private static void addRoom(ItemStack stack) {
        int left = roomsLeft(stack);
        if (left > 1) stack.getOrCreateTag().putInt(TAG, left - 1);
        else if (left == 1) stack.removeTagKey(TAG);
    }
}
