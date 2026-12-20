package net.susu609.the8dungeon.world.inventory;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Selling screen, server side: a chest-like
 * box of {@link #SIZE} sell slots on top,
 * the player inventory below.
 * <p>
 * Only accepted items enter the box (click,
 * drag or shift-click). Buttons (vanilla
 * container-button packet): ALL moves every
 * accepted item of the main inventory except
 * the held one into the box; SELL pays for
 * whole lots and leaves the remainder in the
 * box. Closing gives the box back. Slots are
 * real, so vanilla syncs both sides.
 */
public class ShopSellMenu extends AbstractContainerMenu {
    public static final int SELL = 100, ALL = 105;
    public static final int COLS = 9, ROWS = 3,
            SIZE = COLS * ROWS;
    /** Top of the player inventory (screen
     * leaves a button row above it). */
    public static final int INV_Y = 110;
    private static final double REACH_SQR =
            8 * 8;
    private final @Nullable Entity merchant;
    private final Inventory inv;
    private final SimpleContainer box =
            new SimpleContainer(SIZE);

    public ShopSellMenu(int id, Inventory inv,
                        @Nullable Entity merchant) {
        super(ModMenusRegistry.SHOP_SELL.get(), id);
        this.inv = inv;
        this.merchant = merchant;
        // Positions match ShopSellScreen.
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                addSlot(new SellSlot(box, c + r * COLS,
                        8 + c * 18, 18 + r * 18));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, 9 + c + r * 9,
                        8 + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++)
            addSlot(new Slot(inv, c, 8 + c * 18,
                    INV_Y + 58));
    }

    /** A sell slot accepts only items with a shop price. */
    private static final class SellSlot extends Slot {
        private SellSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return ShopPrices.accepted(stack);
        }
    }

    /** Client constructor (extra data). */
    public ShopSellMenu(int id, Inventory inv,
                        FriendlyByteBuf buf) {
        this(id, inv, inv.player.level()
                .getEntity(buf.readVarInt()));
    }

    public Container box() {
        return box;
    }

    /**
     * Box stacks grouped by item + NBT, so
     * split stacks share one lot count.
     * Equipment is one entry per piece.
     */
    public List<Lot> lots() {
        List<Lot> out = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty()) continue;
            Lot hit = null;
            if (!ShopPrices.isEquipment(s))
                for (Lot l : out)
                    if (ItemStack.isSameItemSameTags(
                            l.key(), s)) hit = l;
            if (hit == null) {
                hit = new Lot(s.copyWithCount(1),
                        new ArrayList<>(), new int[1]);
                out.add(hit);
            }
            hit.slots().add(i);
            hit.count()[0] += s.getCount();
        }
        return out;
    }

    /** Preview; the server recomputes it. */
    public int total() {
        int g = 0;
        for (Lot l : lots()) g += l.quote().gold();
        return g;
    }

    @Override
    public boolean clickMenuButton(
            @NotNull Player p, int id) {
        if (id == ALL) {
            moveAllSellable();
            return true;
        }
        if (id == SELL) {
            sell(p);
            return true;
        }
        return false;
    }

    private void moveAllSellable() {
        for (int i = 0; i < inv.items.size(); i++) {
            if (i == inv.selected) continue;
            ItemStack s = inv.items.get(i);
            if (!ShopPrices.accepted(s)) continue;
            // Same rule as shift-click.
            moveItemStackTo(s, 0, SIZE, false);
        }
        broadcastChanges();
    }

    /** Pays whole lots; remainders stay in
     * the box. Returns gold paid. */
    public int sell(Player p) {
        if (!stillValid(p)) return 0;
        int gold = 0;
        for (Lot l : lots()) {
            ShopPrices.Quote q = l.quote();
            if (!q.sellable()) continue;
            int left = q.consume();
            for (int k = l.slots().size() - 1;
                 k >= 0 && left > 0; k--) {
                ItemStack s = box.getItem(
                        l.slots().get(k));
                int n = Math.min(left, s.getCount());
                s.shrink(n);
                left -= n;
            }
            gold += q.gold();
        }
        if (gold <= 0) return 0;
        box.setChanged();
        inv.placeItemBackInInventory(
                new ItemStack(ShopPrices.CURRENCY,
                        gold));
        p.level().playSound(null, p.blockPosition(),
                SoundEvents.VILLAGER_YES,
                SoundSource.NEUTRAL, 1F, 1F);
        broadcastChanges();
        return gold;
    }

    /** One priced line of the box. */
    public record Lot(ItemStack key,
                      List<Integer> slots,
                      int[] count) {
        public ShopPrices.Quote quote() {
            return ShopPrices.quote(
                    key.copyWithCount(count[0]));
        }
    }

    @Override
    public @NotNull ItemStack quickMoveStack(
            @NotNull Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), old = s.copy();
        if (index < SIZE) {
            if (!moveItemStackTo(s, SIZE,
                    slots.size(), true))
                return ItemStack.EMPTY;
        } else if (!ShopPrices.accepted(s) ||
                !moveItemStackTo(s, 0, SIZE, false))
            return ItemStack.EMPTY;
        if (s.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return old;
    }

    @Override
    public void removed(@NotNull Player p) {
        super.removed(p);
        // Unsold items go back (or drop).
        clearContainer(p, box);
    }

    @Override
    public boolean stillValid(@NotNull Player p) {
        return merchant != null &&
                merchant.isAlive() &&
                p.distanceToSqr(merchant) <= REACH_SQR;
    }
}
