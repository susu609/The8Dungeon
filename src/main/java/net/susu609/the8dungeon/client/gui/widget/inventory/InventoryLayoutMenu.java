package net.susu609.the8dungeon.client.gui.widget.inventory;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Client view of the player's InventoryMenu
 * with
 * the slots in other places. Vanilla slot
 * positions
 * are final, so every slot is wrapped, as the
 * creative screen does. Slot numbers and
 * container
 * id match the real menu: clicks go to the
 * server
 * unchanged.
 */
public final class InventoryLayoutMenu
        extends AbstractContainerMenu {
    private final InventoryMenu menu;

    public InventoryLayoutMenu(
            InventoryMenu menu) {
        super(null, menu.containerId);
        this.menu = menu;
        for (Slot slot : menu.slots)
            addSlot(new PlacedSlot(slot, 0, 0,
                    false));
    }

    /**
     * Vanilla places, except the off hand;
     * the crafting slots stay off.
     */
    public void placeAll(int offhandX,
                         int offhandY,
                         boolean shown) {
        for (int i =
             InventoryMenu.ARMOR_SLOT_START;
             i < InventoryMenu.USE_ROW_SLOT_END;
             i++) {
            Slot slot = menu.slots.get(i);
            place(i, slot.x, slot.y, shown);
        }
        place(InventoryMenu.SHIELD_SLOT,
                offhandX, offhandY, shown);
    }

    private void place(int index, int x, int y,
                       boolean shown) {
        Slot slot = new PlacedSlot(
                menu.slots.get(index), x, y,
                shown);
        slot.index = index;
        slots.set(index, slot);
    }

    @Override
    public @NotNull ItemStack getCarried() {
        return menu.getCarried();
    }

    @Override
    public void setCarried(
            @NotNull ItemStack stack) {
        menu.setCarried(stack);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(
            @NotNull Player player, int index) {
        return menu.quickMoveStack(player,
                index);
    }

    @Override
    public boolean stillValid(
            @NotNull Player player) {
        return menu.stillValid(player);
    }

    @Override
    public void removed(
            @NotNull Player player) {
        menu.removed(player);
    }

    private static final class PlacedSlot
            extends Slot {
        private final Slot target;
        private final boolean shown;

        private PlacedSlot(Slot target, int x,
                           int y,
                           boolean shown) {
            super(target.container,
                    target.getContainerSlot(),
                    x, y);
            this.target = target;
            this.shown = shown;
        }

        @Override
        public boolean isActive() {
            return shown && target.isActive();
        }

        @Override
        public void onTake(
                @NotNull Player player,
                @NotNull ItemStack stack) {
            target.onTake(player, stack);
        }

        @Override
        public boolean mayPlace(
                @NotNull ItemStack stack) {
            return target.mayPlace(stack);
        }

        @Override
        public boolean mayPickup(
                @NotNull Player player) {
            return target.mayPickup(player);
        }

        @Override
        public @NotNull ItemStack getItem() {
            return target.getItem();
        }

        @Override
        public boolean hasItem() {
            return target.hasItem();
        }

        @Override
        public void setByPlayer(
                @NotNull ItemStack stack) {
            target.setByPlayer(stack);
        }

        @Override
        public void set(
                @NotNull ItemStack stack) {
            target.set(stack);
        }

        @Override
        public void setChanged() {
            target.setChanged();
        }

        @Override
        public @NotNull ItemStack remove(
                int amount) {
            return target.remove(amount);
        }

        @Override
        public int getMaxStackSize() {
            return target.getMaxStackSize();
        }

        @Override
        public int getMaxStackSize(
                @NotNull ItemStack stack) {
            return target.getMaxStackSize(
                    stack);
        }

        @Override
        public @Nullable Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            return target.getNoItemIcon();
        }

        @Override
        public boolean isSameInventory(
                @NotNull Slot other) {
            return target.isSameInventory(
                    other);
        }
    }
}
