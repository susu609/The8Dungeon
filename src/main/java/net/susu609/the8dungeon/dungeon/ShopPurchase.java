package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Buying from a shop room: right click on an
 * offer's hitbox, checks, payment.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class ShopPurchase {
    private static final double REACH_SQR =
            6 * 6;

    private ShopPurchase() {
    }

    /**
     * Right click (MAIN hand only) on a
     * shop hitbox. Cancelled on both sides
     * so vanilla does nothing else.
     */
    @SubscribeEvent
    public static void onInteract(
            PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof
                Interaction hit)) return;
        String tag = slotTag(hit);
        if (tag == null) return;
        e.setCanceled(true);
        e.setCancellationResult(
                InteractionResult.SUCCESS);
        if (e.getHand() !=
                InteractionHand.MAIN_HAND ||
                !(e.getEntity() instanceof
                        ServerPlayer p)) return;
        String[] parts = tag.substring(
                        DungeonShop.SLOT_PREFIX.length())
                .split("/");
        buy(p, hit, parts[0],
                Integer.parseInt(parts[1]));
    }

    private static @Nullable String slotTag(
            Entity e) {
        for (String t : e.getTags())
            if (t.startsWith(
                    DungeonShop.SLOT_PREFIX))
                return t;
        return null;
    }

    /**
     * One server transaction. Checks
     * first, then pay + deliver, then mark
     * sold. Nothing is taken on failure.
     */
    public static BuyResult buy(ServerPlayer p,
                                Entity near,
                                String key,
                                int slot) {
        ShopOffers.Data data =
                ShopOffers.Data.get(
                        p.serverLevel());
        Offer o = data.offer(key, slot);
        BuyResult res = check(p, near, o);
        // Runes first: add() can still refuse;
        // then nothing is paid.
        if (res == BuyResult.BOUGHT &&
                o.kind == Kind.RUNE &&
                PlayerRunes.add(p, o.runeId) !=
                        PlayerRunes.AddResult.ADDED)
            res = BuyResult.OWNED;
        if (res != BuyResult.BOUGHT) {
            p.displayClientMessage(
                    message(res, o),
                    true);
            comment(p, near, res, o);
            return res;
        }
        takeGold(p.getInventory(), o.price);
        if (o.kind != Kind.RUNE)
            p.getInventory()
                    .add(o.stack.copy());
        o.sold = true;
        data.setDirty();
        DungeonShop.showSold(
                p.serverLevel(), o);
        p.containerMenu.broadcastChanges();
        playBought(p.serverLevel(),
                near.blockPosition());
        comment(p, near, res, o);
        return res;
    }

    /** What the merchant of the room says
     * about it. */
    private static void comment(
            ServerPlayer p, Entity near,
            BuyResult res, @Nullable Offer o) {
        MerchantEntity m =
                MerchantEntity.nearest(near);
        if (m == null || o == null) return;
        if (res == BuyResult.BOUGHT)
            m.say("bought",
                    o.stack.getHoverName());
        else if (res == BuyResult.NO_GOLD)
            m.say("no_gold", o.price -
                    gold(p.getInventory()));
    }

    /**
     * Why the purchase is refused, or BOUGHT
     * if it may go on. Changes nothing.
     */
    private static BuyResult check(
            ServerPlayer p, Entity near,
            @Nullable Offer o) {
        if (o == null || o.sold)
            return BuyResult.NO_OFFER;
        if (!p.isAlive() || p.isSpectator() ||
                p.distanceToSqr(near) >
                        REACH_SQR)
            return BuyResult.TOO_FAR;
        if (gold(p.getInventory()) < o.price)
            return BuyResult.NO_GOLD;
        if (o.kind == Kind.RUNE)
            return PlayerRunes.get(p)
                    .contains(o.runeId) ?
                    BuyResult.OWNED :
                    BuyResult.BOUGHT;
        return fits(p.getInventory(), o.stack) ?
                BuyResult.BOUGHT :
                BuyResult.FULL;
    }

    private static void playBought(
            ServerLevel level, BlockPos pos) {
        level.playSound(null, pos,
                SoundEvents.VILLAGER_YES,
                SoundSource.NEUTRAL, 1F, 1F);
        level.playSound(null, pos,
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.6F,
                1.4F);
    }

    private static Component message(
            BuyResult r,
            @Nullable Offer o) {
        String k = "shop.susu609.buy.";
        return switch (r) {
            case NO_OFFER ->
                    Component.translatable(
                            k + "sold");
            case TOO_FAR ->
                    Component.translatable(
                            k + "too_far");
            case NO_GOLD ->
                    Component.translatable(
                            k + "no_gold",
                            o == null ? 0 :
                                    o.price);
            case OWNED ->
                    Component.translatable(
                            k + "owned");
            case FULL -> Component.translatable(
                    k + "full");
            case BOUGHT -> Component.empty();
        };
    }

    public static int gold(Inventory inv) {
        return inv.countItem(
                ShopPrices.CURRENCY);
    }

    static void takeGold(Inventory inv,
                         int amount) {
        for (int i = 0;
             i < inv.getContainerSize() &&
                     amount > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ShopPrices.CURRENCY))
                continue;
            int n = Math.min(amount,
                    s.getCount());
            s.shrink(n);
            amount -= n;
        }
    }

    /**
     * Room for the whole stack in the 36
     * main slots (merge first, then empty).
     */
    public static boolean fits(Inventory inv,
                               ItemStack s) {
        int room = 0;
        for (ItemStack in : inv.items) {
            if (in.isEmpty())
                room += s.getMaxStackSize();
            else if (ItemStack.isSameItemSameTags(
                    in, s))
                room += in.getMaxStackSize() -
                        in.getCount();
            if (room >= s.getCount())
                return true;
        }
        return false;
    }

    public enum BuyResult {
        BOUGHT, NO_OFFER, TOO_FAR, NO_GOLD,
        OWNED, FULL
    }
}
