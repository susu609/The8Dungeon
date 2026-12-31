package net.susu609.the8dungeon.dungeon;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.world.torch.TorchBurn;

import java.util.Map;

/**
 * Every shop number lives here: retail
 * prices, buyback rates and item
 * condition. All values are initial
 * balancing values.
 * <p>
 * Rule that blocks buy-and-resell loops:
 * buyback of an item is always strictly
 * lower than what the shop asks for the
 * same item in the same condition.
 */
public final class ShopPrices {
    public static final Item CURRENCY =
            Items.GOLD_NUGGET;

    // ---- Retail ranges (gold nuggets) ----
    public static final int STAT_RUNE_MIN = 7,
            STAT_RUNE_MAX = 9;
    public static final int ABILITY_RUNE_MIN =
            8, ABILITY_RUNE_MAX = 12;
    public static final int RELIC_MIN = 12,
            RELIC_MAX = 16;
    public static final int WEAPON_MIN = 4,
            WEAPON_MAX = 8;

    /** Shop gear spawns with 60-100 %
     * durability (mobs drop 5-10 %). */
    public static final double SHOP_WEAR_MIN =
            0.60, SHOP_WEAR_MAX = 1.0;

    /** Share of the new price paid back
     * for gear at full durability. */
    public static final double
            BUYBACK_SHARE = 0.5;

    /** Loot buyback: item -> how many
     * are needed for 1 gold. */
    public static final Map<Item, Integer>
            LOOT = Map.of(
            Items.ROTTEN_FLESH, 3,
            Items.BONE, 2,
            Items.STRING, 2,
            Items.GUNPOWDER, 1,
            Items.SLIME_BALL, 1,
            Items.FLINT, 2,
            Items.IRON_NUGGET, 3);

    /** Buyback of valuables: item -> gold for
     * one. An ingot of the currency metal pays
     * less than its 9 nuggets. */
    public static final Map<Item, Integer>
            VALUABLES = Map.of(
            Items.GOLD_INGOT, 8,
            Items.IRON_INGOT, 3,
            Items.EMERALD, 3,
            Items.DIAMOND, 6);

    /** Buyback of everything else: how many
     * for 1 gold. Blocks are cheap because the
     * dungeon is made of them. */
    public static final int PER_GOLD_BLOCK = 64,
            PER_GOLD_ITEM = 16,
            PER_GOLD_SMALL_STACK = 4;

    /** Relic at full durability. */
    public static final int RELIC_BUYBACK = 6;

    // ---- Torch condition thresholds ----
    /** Healthy: lit, burn >= 50 % and
     * wear < 25 %. 2 torches -> 1 G. */
    public static final double
            HEALTHY_BURN = 0.5,
            HEALTHY_WEAR = 0.25;
    /** Above 75 % wear a torch counts as
     * extinguished, lit or not. */
    public static final double
            BROKEN_WEAR = 0.75;
    public static final int TORCH_HEALTHY = 2,
            TORCH_WEAK = 3, TORCH_OUT = 4;
    /** Shop torches: gold per torch x100
     * (75 = 0.75 G each, always above the
     * best buyback of 0.5 G). */
    public static final int
            TORCH_RETAIL_CENTS = 75;

    private ShopPrices() {
    }

    /** What selling a stack gives: use
     * {@code consume} items for {@code gold}
     * nuggets. gold == 0: nothing to sell
     * (unknown item or too few). */
    public record Quote(int consume,
                        int gold,
                        int perGold) {
        public static final Quote NONE =
                new Quote(0, 0, 0);

        public boolean sellable() {
            return gold > 0;
        }
    }

    public enum TorchCondition {
        HEALTHY, WEAK, OUT
    }

    /** Condition from TorchBurn NBT, never
     * from vanilla damage. */
    public static TorchCondition torchCondition(
            ItemStack s) {
        double wear = TorchBurn.wearOf(s) /
                (double) TorchBurn.MAX_DURABILITY;
        if (!s.is(Items.TORCH) ||
                wear >= BROKEN_WEAR)
            return TorchCondition.OUT;
        double burn = TorchBurn.burnTicksOf(s) /
                (double) TorchBurn.LIT_TICKS;
        return burn >= HEALTHY_BURN &&
                wear < HEALTHY_WEAR
                ? TorchCondition.HEALTHY
                : TorchCondition.WEAK;
    }

    /** Gear the shop buys back by
     * durability. */
    public static boolean isEquipment(
            ItemStack s) {
        Item i = s.getItem();
        return s.isDamageableItem() &&
                (i instanceof TieredItem ||
                        i instanceof BowItem ||
                        i instanceof CrossbowItem ||
                        i instanceof ArmorItem ||
                        i instanceof ShieldItem);
    }

    /** 0..1 durability left; 1 for items
     * without durability. */
    public static double durability(
            ItemStack s) {
        if (!s.isDamageableItem()) return 1;
        return 1 - s.getDamageValue() /
                (double) s.getMaxDamage();
    }

    /** Price of a comparable NEW item. */
    public static int newPrice(Item i) {
        if (i instanceof TieredItem t)
            return tierPrice(t.getTier());
        if (i instanceof BowItem) return 6;
        if (i instanceof CrossbowItem) return 7;
        if (i instanceof ShieldItem) return 4;
        if (i instanceof ArmorItem a) {
            if (a.getMaterial() ==
                    ArmorMaterials.LEATHER)
                return 3;
            if (a.getMaterial() ==
                    ArmorMaterials.CHAIN ||
                    a.getMaterial() ==
                            ArmorMaterials.GOLD)
                return 5;
            if (a.getMaterial() ==
                    ArmorMaterials.IRON)
                return 7;
            return 10;
        }
        return 1;
    }

    private static int tierPrice(Tier t) {
        if (t == Tiers.WOOD) return 4;
        if (t == Tiers.STONE ||
                t == Tiers.GOLD) return 5;
        if (t == Tiers.IRON) return 7;
        return 10;
    }

    /** Shop price of gear in this
     * condition: 40 % of new + 60 % scaled
     * by durability, never below 2. Always
     * above {@link #gearBuyback}. */
    public static int gearRetail(
            ItemStack s) {
        double r = durability(s);
        int p = (int) Math.ceil(
                newPrice(s.getItem()) *
                        (0.4 + 0.6 * r));
        return Math.max(Math.max(2, p),
                gearBuyback(s) + 1);
    }

    /** max(1, floor(new × 0.5 × ratio)). */
    public static int gearBuyback(
            ItemStack s) {
        return Math.max(1, (int) Math.floor(
                newPrice(s.getItem()) *
                        BUYBACK_SHARE *
                        durability(s)));
    }

    /** Server and screen both call this,
     * so the client never sends prices. */
    public static Quote quote(ItemStack s) {
        if (s.isEmpty()) return Quote.NONE;
        if (isEquipment(s))
            return new Quote(1, gearBuyback(s),
                    1);
        if (!accepted(s)) return Quote.NONE;
        int each = eachGold(s);
        if (each > 0)
            return new Quote(s.getCount(),
                    s.getCount() * each, 1);
        int per;
        if (TorchBurn.isTorchItem(s)) {
            per = switch (torchCondition(s)) {
                case HEALTHY -> TORCH_HEALTHY;
                case WEAK -> TORCH_WEAK;
                case OUT -> TORCH_OUT;
            };
        } else {
            per = LOOT.getOrDefault(s.getItem(),
                    perGold(s));
        }
        int gold = s.getCount() / per;
        return new Quote(gold * per, gold, per);
    }

    /** Gold for one item; 0 if it takes several
     * items for 1 gold. */
    private static int eachGold(ItemStack s) {
        if (s.getItem() instanceof RelicItem)
            return Math.max(1, (int) Math.floor(
                    RELIC_BUYBACK * durability(s)));
        Integer value = VALUABLES.get(s.getItem());
        if (value != null) return value;
        if (TorchBurn.isTorchItem(s) ||
                LOOT.containsKey(s.getItem()))
            return 0;
        return s.getMaxStackSize() == 1 ? 1 : 0;
    }

    private static int perGold(ItemStack s) {
        if (s.getMaxStackSize() <= 16)
            return PER_GOLD_SMALL_STACK;
        return s.getItem() instanceof BlockItem ?
                PER_GOLD_BLOCK : PER_GOLD_ITEM;
    }

    /** The merchant buys everything except the
     * currency and Runes. */
    public static boolean accepted(
            ItemStack s) {
        return !s.isEmpty() &&
                !s.is(CURRENCY) &&
                !s.is(ModItemsRegistry.RUNE.get());
    }

    /** Things a player usually wants to get rid
     * of: what "move all" takes. Food, Relics,
     * potions... only move by hand. */
    public static boolean isLoot(ItemStack s) {
        return isEquipment(s) ||
                TorchBurn.isTorchItem(s) ||
                LOOT.containsKey(s.getItem());
    }
}
