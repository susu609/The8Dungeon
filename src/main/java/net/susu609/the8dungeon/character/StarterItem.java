package net.susu609.the8dungeon.character;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

public enum StarterItem {

    WOODEN_SWORD("wooden_sword", Items.WOODEN_SWORD, 1, 1),
    STONE_SWORD("stone_sword", Items.STONE_SWORD, 1, 2),
    IRON_SWORD("iron_sword", Items.IRON_SWORD, 1, 4), SHIELD("shield", Items.SHIELD, 1, 3),
    BREAD("bread", Items.BREAD, 5, 2), TORCH("torch", Items.TORCH, 16, 1),
    LEATHER_CHESTPLATE("leather_chestplate", Items.LEATHER_CHESTPLATE, 1, 3);

    public final String id;
    public final Item item;
    public final int count;
    public final int cost;

    StarterItem(String id, Item item, int count, int cost) {
        this.id = id;
        this.item = item;
        this.count = count;
        this.cost = cost;
    }

    public static @Nullable StarterItem byId(String id) {
        for (StarterItem entry : values()) {
            if (entry.id.equals(id)) return entry;
        }
        return null;
    }

    public ItemStack createStack() {
        return new ItemStack(item, count);
    }
}