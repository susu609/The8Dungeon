package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.dungeon.ShopPurchase.BuyResult;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import net.susu609.the8dungeon.world.torch.TorchBurn;

import java.util.List;
import java.util.UUID;

/**
 * Shop Room V4. Run:
 * sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class ShopGameTests {
    private static int next;

    private static ServerPlayer player(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(), "shop-test"));
        net.minecraft.network.Connection c =
                new net.minecraft.network.Connection(
                        net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        p.moveTo(at.getX() + 1.5, at.getY() + 1,
                at.getZ() + 1.5);
        return p;
    }

    private static DungeonLayout.Room room(
            int cx, int cz) {
        return new DungeonLayout.Room(0,
                RoomPreset.R16X16, false, cx, cz);
    }

    /** Puts one offer on display in the
     * test area under a unique key. */
    private static String stock(GameTestHelper h,
                                Offer o) {
        String key = "test" + (next++);
        DungeonShop.spawnVisuals(h.getLevel(),
                h.absolutePos(new BlockPos(1, 0, 1)),
                'S', key, o);
        ShopOffers.Data.get(h.getLevel())
                .put(key, List.of(o));
        return key;
    }

    private static Entity hitbox(GameTestHelper h,
                                 Offer o) {
        return h.getLevel().getEntity(o.visuals[2]);
    }

    private static void check(GameTestHelper h,
                              boolean ok,
                              String msg) {
        if (!ok) h.fail(msg);
    }

    @GameTest(template = "empty")
    public static void offerCounts(
            GameTestHelper h) {
        for (int seed = 0; seed < 20; seed++) {
            List<Offer> l = ShopOffers.generate(
                    new WorldRandom(seed), room(3, 4));
            int[] n = new int[Kind.values().length];
            for (Offer o : l) n[o.kind.ordinal()]++;
            check(h, l.size() == 14 && n[0] == 2 &&
                    n[1] == 4 && n[2] == 6 && n[3] == 2,
                    "bad counts " + l.size());
            check(h, !l.get(0).runeId.equals(
                    l.get(1).runeId), "dup rune");
            check(h, !l.get(12).stack.is(
                    l.get(13).stack.getItem()),
                    "dup relic");
            // Deterministic: same seed, same offers.
            List<Offer> again =
                    ShopOffers.generate(
                    new WorldRandom(seed), room(3, 4));
            for (int i = 0; i < 14; i++)
                check(h, again.get(i).price ==
                                l.get(i).price &&
                                ItemStack.matches(
                                        again.get(i).stack,
                                        l.get(i).stack),
                        "not deterministic");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void layoutRotation(
            GameTestHelper h) {
        // side -> where the entrance must be
        for (char side : "SNEW".toCharArray()) {
            for (int x = 7; x <= 8; x++) {
                int[] e = DungeonShop.rotate(x, 15,
                        side);
                boolean ok = switch (side) {
                    case 'S' -> e[1] == 15;
                    case 'N' -> e[1] == 0;
                    case 'E' -> e[0] == 15;
                    default -> e[0] == 0;
                };
                int along = side == 'S' ||
                        side == 'N' ? e[0] : e[1];
                check(h, ok && along >= 7 &&
                        along <= 8, "entrance " + side);
            }
            // Merchant (7, 2) is on the far half.
            int[] m = DungeonShop.rotate(7, 2, side);
            boolean far = switch (side) {
                case 'S' -> m[1] < 8;
                case 'N' -> m[1] > 8;
                case 'E' -> m[0] < 8;
                default -> m[0] > 8;
            };
            check(h, far, "merchant " + side);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void merchantIsSafe(
            GameTestHelper h) {
        MerchantEntity m = ModEntitiesRegistry
                .MERCHANT.get().create(h.getLevel());
        BlockPos p = h.absolutePos(
                new BlockPos(2, 1, 2));
        m.moveTo(p.getX() + 0.5, p.getY(),
                p.getZ() + 0.5);
        h.getLevel().addFreshEntity(m);
        ServerPlayer pl = player(h);
        pl.attack(m);
        check(h, m.getHealth() == m.getMaxHealth(),
                "merchant took damage");
        check(h, !RoomTag.isRoomMob(m),
                "merchant has room tag");
        check(h, !m.removeWhenFarAway(1000),
                "merchant despawns");
        m.discard();
        pl.discard();
        h.succeed();
    }

    private static Offer bread(int price) {
        return new Offer(6, Kind.ITEM,
                new ItemStack(Items.BREAD, 3), "",
                price);
    }

    @GameTest(template = "empty")
    public static void buySucceeds(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        p.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 5));
        Offer o = bread(3);
        String key = stock(h, o);
        Entity hit = hitbox(h, o);
        check(h, ShopPurchase.buy(p, hit, key,
                6) ==
                BuyResult.BOUGHT, "not bought");
        Inventory inv = p.getInventory();
        check(h, ShopPurchase.gold(inv) == 2,
                "wrong gold " +
                        ShopPurchase.gold(inv));
        check(h, inv.countItem(Items.BREAD) == 3,
                "no bread");
        check(h, o.sold && hit.isRemoved(),
                "offer still shown");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void buyWithoutGold(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        p.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 2));
        Offer o = bread(3);
        String key = stock(h, o);
        check(h, ShopPurchase.buy(p,
                        hitbox(h, o),
                        key, 6) == BuyResult.NO_GOLD,
                "bought without gold");
        check(h, ShopPurchase.gold(
                        p.getInventory())
                        == 2 && !o.sold,
                "gold or offer changed");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ownedRuneRejected(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        p.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 20));
        PlayerRunes.add(p, "might");
        Offer o = new Offer(0, Kind.RUNE,
                net.susu609.the8dungeon.world.item
                        .RuneItem.of(ModItemsRegistry
                                .RUNE.get(), "might"),
                "might", 8);
        String key = stock(h, o);
        check(h, ShopPurchase.buy(p,
                        hitbox(h, o),
                        key, 0) == BuyResult.OWNED,
                "duplicate rune sold");
        check(h, ShopPurchase.gold(
                p.getInventory())
                == 20, "charged for owned rune");
        // A new rune goes through PlayerRunes.
        Offer o2 = new Offer(0, Kind.RUNE,
                ItemStack.EMPTY, "harvest", 8);
        String k2 = stock(h, o2);
        check(h, ShopPurchase.buy(p,
                        hitbox(h, o2),
                        k2, 0) == BuyResult.BOUGHT &&
                        PlayerRunes.get(p)
                                .contains("harvest"),
                "rune not granted");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void fullInventoryRejected(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        Inventory inv = p.getInventory();
        inv.setItem(0, new ItemStack(
                Items.GOLD_NUGGET, 64));
        for (int i = 1; i < 36; i++)
            inv.setItem(i, new ItemStack(
                    Items.COBBLESTONE, 64));
        Offer o = bread(3);
        String key = stock(h, o);
        check(h, ShopPurchase.buy(p,
                        hitbox(h, o),
                        key, 6) == BuyResult.FULL,
                "bought into full inventory");
        check(h, ShopPurchase.gold(inv) == 64 &&
                !o.sold, "lost gold");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void doubleBuyAndTwoPlayers(
            GameTestHelper h) {
        ServerPlayer a = player(h), b = player(h);
        a.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 10));
        b.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 10));
        Offer o = bread(3);
        String key = stock(h, o);
        Entity hit = hitbox(h, o);
        check(h,
                ShopPurchase.buy(a, hit, key, 6)
                == BuyResult.BOUGHT, "first failed");
        check(h,
                ShopPurchase.buy(a, hit, key, 6)
                == BuyResult.NO_OFFER, "double click");
        check(h,
                ShopPurchase.buy(b, hit, key, 6)
                == BuyResult.NO_OFFER, "second player");
        check(h, ShopPurchase.gold(
                        a.getInventory())
                        == 7 && ShopPurchase.gold(
                        b.getInventory()) == 10,
                "charged twice");
        a.discard();
        b.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sellManyLootTypes(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        MerchantEntity m = ModEntitiesRegistry
                .MERCHANT.get().create(h.getLevel());
        m.moveTo(p.getX() + 1, p.getY(), p.getZ());
        h.getLevel().addFreshEntity(m);
        Inventory inv = p.getInventory();
        inv.selected = 8;
        inv.setItem(1, new ItemStack(
                Items.ROTTEN_FLESH, 7));     // 2 G
        inv.setItem(2, new ItemStack(
                Items.BONE, 4));             // 2 G
        inv.setItem(3, new ItemStack(
                Items.GUNPOWDER, 2));        // 2 G
        inv.setItem(4, new ItemStack(
                Items.DIRT, 64));            // no loot
        inv.setItem(8, new ItemStack(
                Items.BONE, 10));            // held
        inv.setItem(5, new ItemStack(
                Items.BONE, 3));
        ShopSellMenu menu = new ShopSellMenu(1,
                inv, m);
        // Everything but the currency and Runes.
        check(h, menu.slots.get(0).mayPlace(
                        new ItemStack(Items.DIRT)) &&
                        !menu.slots.get(0).mayPlace(
                                new ItemStack(Items.GOLD_NUGGET)) &&
                        !menu.slots.get(0).mayPlace(
                                new ItemStack(ModItemsRegistry
                                        .RUNE.get())),
                "wrong items accepted");
        menu.clickMenuButton(p, ShopSellMenu.ALL);
        check(h, inv.getItem(4).getCount() == 64 &&
                        inv.getItem(8).getCount() == 10 &&
                        inv.getItem(1).isEmpty() &&
                        inv.getItem(5).isEmpty(),
                "ALL moved wrong items");
        // 7 flesh -> 2 G, 7 bones (split 4+3)
        // -> 3 G, 2 gunpowder -> 2 G.
        int want = menu.total();
        check(h, want == 7, "total " + want);
        menu.clickMenuButton(p, ShopSellMenu.SELL);
        check(h, ShopPurchase.gold(inv) == want,
                "gold " +
                        ShopPurchase.gold(inv));
        // Remainders stay in the box.
        int flesh = 0, bone = 0;
        for (int i = 0; i < ShopSellMenu.SIZE; i++) {
            ItemStack s = menu.box().getItem(i);
            if (s.is(Items.ROTTEN_FLESH))
                flesh += s.getCount();
            if (s.is(Items.BONE)) bone += s.getCount();
        }
        check(h, flesh == 1 && bone == 1,
                "left " + flesh + "/" + bone);
        // Selling again cannot pay twice.
        menu.clickMenuButton(p, ShopSellMenu.SELL);
        check(h, ShopPurchase.gold(inv) == want,
                "sold twice");
        // Closing gives the rest back.
        menu.removed(p);
        check(h, inv.countItem(Items.BONE) == 11 &&
                        inv.countItem(
                                Items.ROTTEN_FLESH) == 1,
                "not returned");
        m.discard();
        p.discard();
        h.succeed();
    }

    private static ItemStack worn(
            net.minecraft.world.item.Item i,
            double left) {
        ItemStack s = new ItemStack(i);
        s.setDamageValue((int) Math.round(
                s.getMaxDamage() * (1 - left)));
        return s;
    }

    @GameTest(template = "empty")
    public static void gearPricedByDurability(
            GameTestHelper h) {
        int full = ShopPrices.quote(worn(
                Items.IRON_SWORD, 1)).gold();
        int half = ShopPrices.quote(worn(
                Items.IRON_SWORD, 0.5)).gold();
        int mob = ShopPrices.quote(worn(
                Items.IRON_SWORD, 0.07)).gold();
        check(h, full == 3 && half == 1 &&
                mob == 1, full + "/" + half + "/" + mob);
        check(h, ShopPrices.quote(worn(
                        Items.STONE_SWORD, 1)).gold() <
                        full, "material ignored");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void torchPricedByNbt(
            GameTestHelper h) {
        ItemStack healthy = new ItemStack(
                Items.TORCH, 4);
        ItemStack weak = new ItemStack(
                Items.TORCH, 6);
        weak.getOrCreateTag().putInt(
                TorchBurn.TAG_BURN, 1000);
        ItemStack out = new ItemStack(
                ModItemsRegistry.TORCH_OFF.get(), 8);
        ItemStack worn = new ItemStack(
                Items.TORCH, 4);
        TorchBurn.setWear(worn,
                TorchBurn.MAX_DURABILITY - 2);
        check(h, ShopPrices.quote(healthy).gold()
                == 2, "healthy");
        check(h, ShopPrices.quote(weak).gold()
                == 2, "weak");
        check(h, ShopPrices.quote(out).gold()
                == 2, "out");
        check(h, ShopPrices.quote(worn).gold()
                == 1, "worn torch valued as healthy");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void noBuyResellProfit(
            GameTestHelper h) {
        for (int seed = 0; seed < 200; seed++)
            for (Offer o : ShopOffers.generate(
                    new WorldRandom(seed),
                    room(seed % 7, 2))) {
                int back = ShopPrices.quote(
                        o.stack).gold();
                check(h, back < o.price,
                        o.stack + " resells for " +
                                back + " >= " + o.price);
            }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void offersSurviveReload(
            GameTestHelper h) {
        ShopOffers.Data d =
                new ShopOffers.Data();
        List<Offer> l = ShopOffers.generate(
                new WorldRandom(42), room(1, 1));
        l.get(3).sold = true;
        d.put("k", l);
        ShopOffers.Data back = ShopOffers.Data
                .load(d.save(new CompoundTag()));
        List<Offer> r = back.offers("k");
        check(h, r != null && r.size() == 14,
                "offers lost");
        for (int i = 0; i < 14; i++)
            check(h, r.get(i).sold == l.get(i).sold
                            && r.get(i).price == l.get(i).price
                            && ItemStack.matches(
                            r.get(i).stack, l.get(i).stack)
                            && r.get(i).runeId.equals(
                            l.get(i).runeId),
                    "offer " + i + " changed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rebuildCleansShop(
            GameTestHelper h) {
        Offer o = bread(1);
        String key = stock(h, o);
        MerchantEntity m = ModEntitiesRegistry
                .MERCHANT.get().create(h.getLevel());
        BlockPos p = h.absolutePos(
                new BlockPos(2, 1, 2));
        m.moveTo(p.getX(), p.getY(), p.getZ());
        m.addTag(DungeonShop.TAG);
        h.getLevel().addFreshEntity(m);
        AABB area = new AABB(h.absolutePos(
                BlockPos.ZERO)).inflate(8);
        DungeonShop.clear(h.getLevel(), area);
        check(h, m.isRemoved() &&
                hitbox(h, o) == null, "entities left");
        check(h, ShopOffers.Data.get(
                        h.getLevel())
                .offer(key, 6) == null, "offers left");
        h.succeed();
    }

    /** Only the price floats in the room, and the
     * hitbox carries it for the client tooltip. */
    @GameTest(template = "empty")
    public static void labelShowsOnlyPrice(
            GameTestHelper h) {
        Offer o = bread(3);
        stock(h, o);
        String text = h.getLevel()
                .getEntity(o.visuals[1])
                .saveWithoutId(new CompoundTag())
                .getString("text");
        check(h, text.contains("shop.susu609.price")
                        && !text.contains("bread"),
                "label " + text);
        check(h, DungeonShop.priceOf(
                        hitbox(h, o).getCustomName()) == 3,
                "hitbox has no price");
        for (UUID id : o.visuals)
            h.getLevel().getEntity(id).discard();
        h.succeed();
    }

    /** Buying at the merchant: pays, delivers,
     * marks the line sold, sells once. */
    @GameTest(template = "empty")
    public static void buyFromMerchant(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        p.getInventory().add(new ItemStack(
                Items.GOLD_NUGGET, 10));
        MerchantEntity m = ModEntitiesRegistry
                .MERCHANT.get().create(h.getLevel());
        m.moveTo(p.getX() + 1, p.getY(), p.getZ());
        h.getLevel().addFreshEntity(m);
        Offer o = bread(3);
        String key = stock(h, o);
        ShopSellMenu menu = new ShopSellMenu(1,
                p.getInventory(), m, key, List.of(o));
        menu.clickMenuButton(p, ShopSellMenu.BUY);
        menu.clickMenuButton(p, ShopSellMenu.BUY);
        menu.clickMenuButton(p, ShopSellMenu.BUY + 1);
        Inventory inv = p.getInventory();
        check(h, inv.countItem(Items.BREAD) == 3 &&
                        ShopPurchase.gold(inv) == 7,
                "bread " + inv.countItem(Items.BREAD) +
                        " gold " + ShopPurchase.gold(inv));
        check(h, menu.isSold(0) && o.sold,
                "still for sale");
        check(h, m.speech().isPresent(),
                "merchant says nothing");
        m.discard();
        p.discard();
        for (UUID id : o.visuals) {
            Entity e = h.getLevel().getEntity(id);
            if (e != null) e.discard();
        }
        h.succeed();
    }

    /** Every item has a price; a stack of plain
     * blocks is worth little. */
    @GameTest(template = "empty")
    public static void everyItemHasAPrice(
            GameTestHelper h) {
        for (net.minecraft.world.item.Item i :
                net.minecraftforge.registries
                        .ForgeRegistries.ITEMS) {
            ItemStack s = new ItemStack(i);
            if (!ShopPrices.accepted(s)) continue;
            s.setCount(s.getMaxStackSize());
            check(h, ShopPrices.quote(s).sellable(),
                    "no price for " + s);
        }
        check(h, ShopPrices.quote(new ItemStack(
                        Items.STONE, 64)).gold() == 1,
                "blocks are too expensive");
        h.succeed();
    }

    /** A visitor is greeted without doing
     * anything. */
    @GameTest(template = "empty",
            timeoutTicks = 100)
    public static void merchantGreetsVisitor(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        MerchantEntity m = ModEntitiesRegistry
                .MERCHANT.get().create(h.getLevel());
        m.moveTo(p.getX() + 1, p.getY(), p.getZ());
        h.getLevel().addFreshEntity(m);
        h.succeedWhen(() -> {
            check(h, m.speech().isPresent(),
                    "no greeting");
            m.discard();
            p.discard();
        });
    }
}
