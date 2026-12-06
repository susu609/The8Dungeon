package net.susu609.the8dungeon.world.inventory;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Selling screen, server side. No slots:
 * the list is the player's own inventory.
 * <p>
 * The client only sends button ids
 * (vanilla container-button packet):
 * 0..35 toggle a slot, SELL sells. Prices
 * are always computed here from the real
 * ItemStack, so the client cannot set them.
 * The selection is cleared after a sale,
 * so a second click sells nothing.
 */
public class ShopSellMenu extends AbstractContainerMenu {
    public static final int SELL = 100,
            CLEAR = 101;
    private static final double REACH_SQR =
            8 * 8;
    private final @Nullable Entity merchant;
    private final Inventory inv;
    /** Selected main-inventory slots. */
    public final TreeSet<Integer> selected =
            new TreeSet<>();

    public ShopSellMenu(int id, Inventory inv,
                        @Nullable Entity merchant) {
        super(ModMenusRegistry.SHOP_SELL.get(), id);
        this.inv = inv;
        this.merchant = merchant;
    }

    /** Client constructor (extra data). */
    public ShopSellMenu(int id, Inventory inv,
                        FriendlyByteBuf buf) {
        this(id, inv, inv.player.level()
                .getEntity(buf.readVarInt()));
    }

    /** Slots the player may sell: main
     * inventory minus the held hotbar slot.
     * Armor and off-hand are other lists. */
    public static boolean sellableSlot(
            Inventory inv, int slot) {
        return slot >= 0 && slot < inv.items.size()
                && slot != inv.selected &&
                ShopPrices.accepted(
                        inv.items.get(slot));
    }

    /** Rows for the screen, in slot order. */
    public List<Integer> rows() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++)
            if (sellableSlot(inv, i)) out.add(i);
        return out;
    }

    public int total() {
        int sum = 0;
        for (int i : selected)
            if (sellableSlot(inv, i))
                sum += ShopPrices.quote(
                        inv.items.get(i)).gold();
        return sum;
    }

    @Override
    public boolean clickMenuButton(
            @NotNull Player p, int id) {
        if (id == CLEAR) {
            selected.clear();
            return true;
        }
        if (id == SELL) {
            if (p instanceof ServerPlayer sp)
                sell(sp);
            selected.clear();
            return true;
        }
        if (!sellableSlot(inv, id)) return false;
        if (!selected.remove(id)) selected.add(id);
        return true;
    }

    /** Re-checks every slot, takes only
     * full batches, then pays. Returns gold
     * paid. */
    public int sell(ServerPlayer p) {
        if (!stillValid(p)) return 0;
        int gold = 0;
        for (int i : selected) {
            if (!sellableSlot(inv, i)) continue;
            ItemStack s = inv.items.get(i);
            ShopPrices.Quote q =
                    ShopPrices.quote(s);
            if (!q.sellable()) continue;
            s.shrink(q.consume());
            gold += q.gold();
        }
        selected.clear();
        if (gold <= 0) return 0;
        // Full inventory: what does not fit
        // drops at the player's feet.
        inv.placeItemBackInInventory(
                new ItemStack(ShopPrices.CURRENCY,
                        gold));
        p.level().playSound(null, p.blockPosition(),
                SoundEvents.VILLAGER_YES,
                SoundSource.NEUTRAL, 1F, 1F);
        broadcastChanges();
        return gold;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(
            @NotNull Player p, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player p) {
        return merchant != null &&
                merchant.isAlive() &&
                p.distanceToSqr(merchant) <= REACH_SQR;
    }
}
