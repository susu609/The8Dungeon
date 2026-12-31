package net.susu609.the8dungeon.dungeon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.saveddata.SavedData;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.relic.Dice6;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * What a shop room sells: the offers, how
 * they are rolled and where they are saved.
 * <p>
 * Source of truth: {@link Data} (one
 * SavedData per level).
 */
public final class ShopOffers {
    private ShopOffers() {
    }

    /**
     * Exactly 14 offers: 2 runes, 4
     * weapons, 6 items, 2 relics. Same seed +
     * room -> same offers.
     */
    public static List<Offer> generate(
            WorldRandom world, Room room) {
        WorldRandom r = world.fork("shop")
                .at(room.cx(), room.cz());
        List<Offer> out = new ArrayList<>();
        // Runes: 1 stat + 1 ability (two
        // different lists -> never the same).
        List<RuneDefinition> stat =
                new ArrayList<>(), ability =
                new ArrayList<>();
        for (RuneDefinition d :
                RuneRegistry.all())
            (d.effect().isStat() ? stat :
                    ability)
                    .add(d);
        out.add(rune(0, pick(r, stat),
                r.nextRange(
                        ShopPrices.STAT_RUNE_MIN,
                        ShopPrices.STAT_RUNE_MAX)));
        out.add(rune(1, pick(r, ability),
                r.nextRange(
                        ShopPrices.ABILITY_RUNE_MIN,
                        ShopPrices.ABILITY_RUNE_MAX)));
        // Weapons: sword, axe, bow, random.
        int[] types = {0, 1, 2, r.nextInt(3)};
        for (int i = 0; i < 4; i++) {
            ItemStack w = weapon(r, types[i]);
            int price = Math.max(
                    Math.min(
                            ShopPrices.gearRetail(
                                    w),
                            ShopPrices.WEAPON_MAX),
                    ShopPrices.WEAPON_MIN);
            out.add(new Offer(2 + i,
                    Kind.WEAPON,
                    w, "", Math.max(price,
                    ShopPrices.gearBuyback(w) +
                            1)));
        }
        // Items: one per category.
        for (int c = 0; c < 6; c++)
            out.add(item(r, 6 + c, c));
        addRelics(r, out);
        return out;
    }

    /** Two different Relics, new and charged. */
    private static void addRelics(
            WorldRandom r, List<Offer> out) {
        List<RelicItem> pool =
                new ArrayList<>(RelicItem.all());
        for (int i = 0; i < 2; i++) {
            RelicItem relic = pool.remove(
                    r.nextInt(pool.size()));
            out.add(new Offer(out.size(), Kind.RELIC,
                    new ItemStack(relic), "",
                    r.nextRange(ShopPrices.RELIC_MIN,
                            ShopPrices.RELIC_MAX)));
        }
    }

    private static <T> T pick(WorldRandom r,
                              List<T> l) {
        return l.get(r.nextInt(l.size()));
    }

    private static Offer rune(int slot,
                              RuneDefinition d,
                              int price) {
        return new Offer(slot, Kind.RUNE,
                RuneItem.of(
                        ModItemsRegistry.RUNE.get(),
                        d.id()), d.id(), price);
    }

    /**
     * The offer that takes the place of o
     * (Dice 6), null if o is neither Rune nor
     * Relic. A stat Rune stays a stat Rune,
     * because the price stays.
     */
    static @Nullable Offer reroll(
            ServerPlayer p, Offer o) {
        RuneDefinition old =
                RuneRegistry.get(o.runeId);
        if (old != null) {
            RuneDefinition d = Dice6.otherRune(p,
                    o.runeId,
                    r -> r.effect().isStat() ==
                            old.effect().isStat());
            return d == null ? null :
                    rune(o.slot, d, o.price);
        }
        if (!(o.stack.getItem() instanceof
                RelicItem relic)) return null;
        RelicItem other =
                Dice6.otherRelic(p, relic);
        return other == null ? null :
                new Offer(o.slot, o.kind,
                        new ItemStack(other), "",
                        o.price);
    }

    /**
     * Floor 1 pool; wood is rare, iron
     * uncommon.
     */
    private static ItemStack weapon(
            WorldRandom r, int type) {
        Item[][] pool = {
                {Items.WOODEN_SWORD,
                        Items.STONE_SWORD,
                        Items.STONE_SWORD,
                        Items.IRON_SWORD},
                {Items.WOODEN_AXE,
                        Items.STONE_AXE,
                        Items.STONE_AXE,
                        Items.IRON_AXE},
                {Items.BOW}};
        return worn(r, new ItemStack(
                pick(r, List.of(pool[type]))));
    }

    /**
     * 60-100 % durability left.
     */
    private static ItemStack worn(WorldRandom r,
                                  ItemStack s) {
        double left = ShopPrices.SHOP_WEAR_MIN +
                r.nextDouble() *
                        (ShopPrices.SHOP_WEAR_MAX -
                                ShopPrices.SHOP_WEAR_MIN);
        s.setDamageValue((int) Math.round(
                s.getMaxDamage() * (1 - left)));
        return s;
    }

    private static ItemStack potion(Potion p) {
        return PotionUtils.setPotion(
                new ItemStack(Items.POTION), p);
    }

    /**
     * Price = count × cents / 100, rounded
     * up, kept in 1..4.
     */
    private static Offer stack(int slot,
                               ItemStack s,
                               int cents) {
        int p = (int) Math.ceil(
                s.getCount() * cents / 100.0);
        return new Offer(slot, Kind.ITEM, s, "",
                Math.max(1, Math.min(4, p)));
    }

    private static Offer item(WorldRandom r,
                              int slot,
                              int cat) {
        return switch (cat) {
            case 0 -> switch (r.nextInt(3)) {
                case 0 -> stack(slot,
                        new ItemStack(
                                Items.BREAD,
                                r.nextRange(2,
                                        4)),
                        40);
                case 1 -> stack(slot,
                        new ItemStack(
                                Items.APPLE,
                                r.nextRange(2,
                                        4)),
                        35);
                default -> stack(slot,
                        new ItemStack(
                                Items.COOKED_BEEF,
                                r.nextRange(1,
                                        3)),
                        60);
            };
            case 1 -> switch (r.nextInt(3)) {
                case 0 -> stack(slot,
                        potion(Potions.HEALING),
                        300);
                case 1 -> stack(slot, potion(
                                Potions.REGENERATION),
                        300);
                default -> stack(slot,
                        new ItemStack(
                                Items.MILK_BUCKET),
                        200);
            };
            case 2 -> stack(slot, new ItemStack(
                            Items.TORCH,
                            r.nextRange(3, 5)),
                    ShopPrices.TORCH_RETAIL_CENTS);
            case 3 -> stack(slot, new ItemStack(
                    Items.ARROW,
                    r.nextRange(8, 16)), 12);
            case 4 -> {
                ItemStack s =
                        worn(r, new ItemStack(
                                pick(r,
                                        List.of(Items.SHIELD,
                                                Items.LEATHER_HELMET,
                                                Items.LEATHER_CHESTPLATE,
                                                Items.CHAINMAIL_HELMET))));
                int p = Math.min(4,
                        ShopPrices.gearRetail(
                                s));
                yield new Offer(slot, Kind.ITEM,
                        s,
                        "", Math.max(p,
                        ShopPrices.gearBuyback(
                                s) + 1));
            }
            default -> switch (r.nextInt(3)) {
                case 0 -> stack(slot,
                        potion(Potions.SWIFTNESS),
                        200);
                case 1 -> stack(slot, potion(
                                Potions.NIGHT_VISION),
                        200);
                default -> stack(slot,
                        potion(Potions.STRENGTH),
                        300);
            };
        };
    }

    /**
     * Order = slot order in the room. symbol: the
     * cells of this kind in DungeonShop.LAYOUT.
     */
    public enum Kind {
        RUNE('R'), WEAPON('W'), ITEM('I'),
        RELIC('L');

        final char symbol;

        Kind(char symbol) {
            this.symbol = symbol;
        }
    }

    /**
     * One offer. kind RUNE: runeId set,
     * stack = rune item (for display).
     */
    public static final class Offer {
        public final int slot;
        public final Kind kind;
        public final ItemStack stack;
        public final String runeId;
        public final int price;
        /**
         * Item display, label, hitbox.
         */
        public final UUID[] visuals =
                new UUID[3];
        public boolean sold;

        public Offer(int slot, Kind kind,
                     ItemStack stack,
                     String runeId, int price) {
            this.slot = slot;
            this.kind = kind;
            this.stack = stack;
            this.runeId = runeId;
            this.price = price;
        }

        static Offer load(CompoundTag t) {
            Offer o =
                    new Offer(t.getInt("slot"),
                            Kind.valueOf(
                                    t.getString(
                                            "kind")),
                            ItemStack.of(
                                    t.getCompound(
                                            "stack")),
                            t.getString("rune"),
                            t.getInt("price"));
            o.sold = t.getBoolean("sold");
            for (int i = 0; i < 3; i++)
                if (t.hasUUID("v" + i))
                    o.visuals[i] =
                            t.getUUID("v" + i);
            return o;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("slot", slot);
            t.putString("kind", kind.name());
            t.put("stack",
                    stack.save(
                            new CompoundTag()));
            t.putString("rune", runeId);
            t.putInt("price", price);
            t.putBoolean("sold", sold);
            for (int i = 0; i < 3; i++)
                if (visuals[i] != null)
                    t.putUUID("v" + i,
                            visuals[i]);
            return t;
        }
    }

    /**
     * data/susu609_shop.dat: offers per
     * shop room. Cleared on rebuild.
     */
    public static final class Data
            extends SavedData {
        private static final String NAME =
                "susu609_shop";
        private final Map<String, List<Offer>>
                shops = new HashMap<>();

        public static Data get(ServerLevel l) {
            return l.getDataStorage()
                    .computeIfAbsent(Data::load,
                            Data::new, NAME);
        }

        public static Data load(
                CompoundTag tag) {
            Data d = new Data();
            for (String k : tag.getAllKeys()) {
                List<Offer> l =
                        new ArrayList<>();
                for (Tag t : tag.getList(k,
                        Tag.TAG_COMPOUND))
                    l.add(Offer.load(
                            (CompoundTag) t));
                d.shops.put(k, l);
            }
            return d;
        }

        @Override
        public CompoundTag save(
                CompoundTag tag) {
            shops.forEach((k, l) -> {
                ListTag list = new ListTag();
                for (Offer o : l)
                    list.add(o.save());
                tag.put(k, list);
            });
            return tag;
        }

        public @Nullable List<Offer> offers(
                String key) {
            return shops.get(key);
        }

        public @Nullable Offer offer(String key,
                                     int slot) {
            List<Offer> l = shops.get(key);
            if (l == null) return null;
            for (Offer o : l)
                if (o.slot == slot) return o;
            return null;
        }

        public void put(String key,
                        List<Offer> offers) {
            shops.put(key, offers);
            setDirty();
        }

        public void clear() {
            shops.clear();
            setDirty();
        }
    }
}
