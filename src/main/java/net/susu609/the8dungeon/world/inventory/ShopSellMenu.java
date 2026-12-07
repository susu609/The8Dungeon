package net.susu609.the8dungeon.world.inventory;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Selling screen, server side. No slots:
 * the list is the player's own inventory,
 * grouped by item + NBT.
 * <p>
 * The client only sends button ids
 * (vanilla container-button packet):
 * 0..35 select the group holding that
 * slot, DEC/INC/MAX change the quantity,
 * SELL sells. Selection and quantity live
 * here and reach the client through two
 * DataSlots (sent only when they change).
 * Prices and counts are always computed
 * here from the real inventory.
 */
public class ShopSellMenu extends AbstractContainerMenu {
    public static final int SELL = 100,
            CLEAR = 101, DEC = 102, INC = 103,
            MAX = 104;
    private static final double REACH_SQR =
            8 * 8;
    private final @Nullable Entity merchant;
    private final Inventory inv;
    /**
     * A slot of the selected group, or -1.
     */
    private final DataSlot selected =
            DataSlot.standalone();
    /**
     * Lots chosen (a lot = lotSize items
     * paid lotGold nuggets).
     */
    private final DataSlot qty =
            DataSlot.standalone();

    public ShopSellMenu(int id, Inventory inv,
                        @Nullable Entity merchant) {
        super(ModMenusRegistry.SHOP_SELL.get(), id);
        this.inv = inv;
        this.merchant = merchant;
        selected.set(-1);
        addDataSlot(selected);
        addDataSlot(qty);
    }

    /**
     * Rows, in first-slot order. Same code
     * on both sides, on each side's own
     * inventory copy.
     */
    public List<Group> groups() {
        List<ItemStack> keys =
                new ArrayList<>();
        List<List<Integer>> slots =
                new ArrayList<>();
        for (int i = 0; i < inv.items.size();
             i++) {
            if (!sellableSlot(inv, i)) continue;
            ItemStack s = inv.items.get(i);
            int k = 0;
            while (k < keys.size() &&
                    !ItemStack.isSameItemSameTags(
                            keys.get(k), s))
                k++;
            if (k == keys.size()) {
                keys.add(s);
                slots.add(new ArrayList<>());
            }
            slots.get(k).add(i);
        }
        List<Group> out = new ArrayList<>();
        for (int k = 0; k < keys.size(); k++) {
            ItemStack key = keys.get(k);
            int owned = 0;
            for (int i : slots.get(k))
                owned += inv.items.get(i)
                        .getCount();
            // Price of one lot, from the
            // unchanged per-stack quote.
            int size = Math.max(1, ShopPrices
                    .quote(key).perGold());
            int gold = ShopPrices.quote(
                            key.copyWithCount(size))
                    .gold();
            out.add(new Group(
                    key.copyWithCount(1),
                    slots.get(k), owned, size,
                    gold));
        }
        return out;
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

    public @Nullable Group selectedGroup() {
        int s = selected.get();
        for (Group g : groups())
            if (g.has(s)) return g;
        return null;
    }

    public int selectedSlot() {
        return selected.get();
    }

    public int quantity() {
        return qty.get();
    }

    /** Preview; the server recomputes it. */
    public int total() {
        Group g = selectedGroup();
        return g == null ? 0 :
                Math.min(qty.get(),
                g.maxLots()) * g.lotGold();
    }

    @Override
    public boolean clickMenuButton(
            @NotNull Player p, int id) {
        Group g = selectedGroup();
        switch (id) {
            case CLEAR -> {
                selected.set(-1);
                qty.set(0);
                return true;
            }
            case SELL -> {
                if (p instanceof ServerPlayer sp)
                    sell(sp);
                return true;
            }
            case DEC, INC, MAX -> {
                if (g == null) return false;
                int q = id == MAX ? g.maxLots()
                        : qty.get() + (id == INC
                        ? 1 : -1);
                qty.set(Math.max(Math.min(1,
                                g.maxLots()),
                        Math.min(q,
                                g.maxLots())));
                return true;
            }
            default -> {
                if (!sellableSlot(inv, id))
                    return false;
                selected.set(id);
                Group n = selectedGroup();
                qty.set(n == null ? 0 :
                        Math.min(1,
                                n.maxLots()));
                return true;
            }
        }
    }

    /** Re-reads the inventory, clamps the
     * quantity, takes the items, pays, then
     * pushes the changed slots to the client.
     * Returns gold paid. */
    public int sell(ServerPlayer p) {
        if (!stillValid(p)) return 0;
        Group g = selectedGroup();
        if (g == null) return 0;
        int lots = Math.min(qty.get(),
                g.maxLots());
        if (lots <= 0) return 0;
        ItemStack key = g.icon();
        int left = lots * g.lotSize();
        // Take from the last slots first, so
        // the first slot (the anchor) lasts.
        for (int k = g.slots().size() - 1;
             k >= 0 && left > 0; k--) {
            ItemStack s = inv.items.get(
                    g.slots().get(k));
            int n = Math.min(left,
                    s.getCount());
            s.shrink(n);
            left -= n;
        }
        int gold = lots * g.lotGold();
        // Full inventory: what does not fit
        // drops at the player's feet.
        inv.placeItemBackInInventory(
                new ItemStack(ShopPrices.CURRENCY,
                        gold));
        reselect(key);
        p.level().playSound(null, p.blockPosition(),
                SoundEvents.VILLAGER_YES,
                SoundSource.NEUTRAL, 1F, 1F);
        syncInventory(p);
        broadcastChanges();
        return gold;
    }

    /**
     * Keeps the same item selected if any
     * is left, with the quantity clamped.
     */
    private void reselect(ItemStack key) {
        for (Group n : groups())
            if (ItemStack.isSameItemSameTags(
                    n.icon(), key)) {
                selected.set(n.slots().get(0));
                qty.set(Math.max(Math.min(1,
                        n.maxLots()), Math.min(
                        qty.get(),
                        n.maxLots())));
                return;
            }
        selected.set(-1);
        qty.set(0);
    }

    /**
     * This menu has no slots, so vanilla
     * does not send inventory changes while
     * it is open (only the open menu is
     * synced). Send the main inventory once,
     * after a sale only; window -2 writes
     * straight into the client Inventory.
     */
    private void syncInventory(ServerPlayer p) {
        for (int i = 0; i < inv.items.size();
             i++)
            p.connection.send(
                    new ClientboundContainerSetSlotPacket(
                            -2, 0, i,
                            inv.items.get(i).copy()));
    }

    /**
     * One row: same item and same NBT
     * (so same durability / torch state,
     * hence same price).
     */
    public record Group(ItemStack icon,
                        List<Integer> slots,
                        int owned, int lotSize,
                        int lotGold) {
        public int maxLots() {
            return lotGold <= 0 ? 0
                    : owned / lotSize;
        }

        public boolean has(int slot) {
            return slots.contains(slot);
        }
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
