package net.susu609.the8dungeon.world.entity.ai;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.DungeonShop;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.dungeon.ShopPurchase;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The merchant greets a visitor, then now and then recommends something that fits the visitor:
 * what they are looking at, a weapon when theirs is almost broken, or selling their loot.
 * While talking about an offer the merchant looks at it first, then at the visitor.
 */
public final class MerchantPitchGoal extends Goal {
    private static final double RANGE = 16, LOOK_RANGE = 6;
    /** Ticks after which a returning visitor is greeted again. */
    private static final int FORGET = 1200;
    private static final int TALK = 70, LOOK_AT_OFFER = 35;
    private static final int PAUSE_MIN = 160, PAUSE_RANDOM = 160;
    /** Someone examining an offer gets an answer sooner. */
    private static final int PAUSE_INTEREST = 50;
    private static final double ALMOST_BROKEN = 0.25;
    private static final int LOOT_WORTH = 3;

    private final MerchantEntity merchant;
    /** Visitor -> last tick seen. */
    private final Map<UUID, Integer> seen = new HashMap<>();
    private @Nullable ServerPlayer visitor;
    private @Nullable Offer topic;
    private @Nullable Offer lastPitched;
    private int talked;
    private int lastTalk;
    private int nextTalk;

    public MerchantPitchGoal(MerchantEntity merchant) {
        this.merchant = merchant;
        setFlags(EnumSet.of(Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!(merchant.level().getNearestPlayer(merchant, RANGE) instanceof ServerPlayer player)
                || !merchant.getSensing().hasLineOfSight(player)) return false;
        visitor = player;
        Integer last = seen.put(player.getUUID(), merchant.tickCount);
        if (last == null || merchant.tickCount - last > FORGET) {
            topic = null;
            merchant.say("greet", player.getDisplayName());
            return true;
        }
        Offer examined = examined(player, offers());
        boolean interested = examined != null && examined != lastPitched
                && merchant.tickCount >= lastTalk + PAUSE_INTEREST;
        if (!interested && merchant.tickCount < nextTalk) return false;
        speak(player, examined);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return talked < TALK && visitor != null && visitor.isAlive() && merchant.distanceToSqr(visitor) < RANGE * RANGE;
    }

    @Override
    public void start() {
        talked = 0;
    }

    @Override
    public void stop() {
        lastTalk = merchant.tickCount;
        nextTalk = lastTalk + PAUSE_MIN + merchant.getRandom().nextInt(PAUSE_RANDOM);
        visitor = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        talked++;
        if (visitor == null) return;
        seen.put(visitor.getUUID(), merchant.tickCount);
        Entity shown = talked < LOOK_AT_OFFER && topic != null ? hitbox(topic) : null;
        merchant.getLookControl().setLookAt(shown != null ? shown : visitor);
    }

    private List<Offer> offers() {
        DungeonShop.Stock stock = DungeonShop.stockAt((ServerLevel) merchant.level(), merchant.blockPosition());
        return stock == null ? List.of() : stock.offers().stream().filter(offer -> !offer.sold).toList();
    }

    private void speak(ServerPlayer player, @Nullable Offer examined) {
        List<Offer> offers = offers();
        ItemStack held = player.getMainHandItem();
        List<Offer> weapons = offers.stream().filter(offer -> offer.kind == Kind.WEAPON).toList();
        topic = null;
        if (examined != null && examined != lastPitched) pitch(examined);
        else if (ShopPrices.isEquipment(held) && ShopPrices.durability(held) < ALMOST_BROKEN && !weapons.isEmpty()
                && merchant.getRandom().nextBoolean()) {
            topic = weapons.get(merchant.getRandom().nextInt(weapons.size()));
            merchant.say("worn", held.getHoverName(), topic.stack.getHoverName(), topic.price);
        } else if (offers.isEmpty()) merchant.say("empty");
        else if (merchant.getRandom().nextInt(3) == 0 && lootWorth(player.getInventory()) >= LOOT_WORTH)
            merchant.say("loot");
        else pitch(pick(player, offers));
    }

    private void pitch(Offer offer) {
        topic = lastPitched = offer;
        merchant.say(offer.kind.name().toLowerCase(Locale.ROOT), offer.stack.getHoverName(), offer.price);
    }

    /** Something the visitor can pay, if there is any; not the same twice in a row. */
    private Offer pick(ServerPlayer player, List<Offer> offers) {
        int gold = ShopPurchase.gold(player.getInventory());
        List<Offer> fresh = offers.size() == 1 ? offers : offers.stream().filter(offer -> offer != lastPitched).toList();
        List<Offer> affordable = fresh.stream().filter(offer -> offer.price <= gold).toList();
        List<Offer> from = affordable.isEmpty() ? fresh : affordable;
        return from.get(merchant.getRandom().nextInt(from.size()));
    }

    /** The offer under the visitor's crosshair. */
    private @Nullable Offer examined(ServerPlayer player, List<Offer> offers) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(LOOK_RANGE));
        for (Offer offer : offers) {
            Entity hitbox = hitbox(offer);
            if (hitbox != null && hitbox.getBoundingBox().clip(eye, end).isPresent()) return offer;
        }
        return null;
    }

    private @Nullable Entity hitbox(Offer offer) {
        return offer.visuals[2] == null ? null : ((ServerLevel) merchant.level()).getEntity(offer.visuals[2]);
    }

    private static int lootWorth(Inventory inventory) {
        int gold = 0;
        for (int i = 0; i < inventory.items.size(); i++) {
            ItemStack stack = inventory.items.get(i);
            if (i != inventory.selected && ShopPrices.isLoot(stack)) gold += ShopPrices.quote(stack).gold();
        }
        return gold;
    }
}
