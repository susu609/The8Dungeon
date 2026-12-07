package net.susu609.the8dungeon.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.datagen.RuneDescriber;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Door;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shop room: layout, merchandise and
 * purchases.
 * <p>
 * Source of truth: {@link Data} (one
 * SavedData per level). Display, label and
 * hitbox entities only point at an offer
 * through a tag; they never hold items.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class DungeonShop {
    /** On every shop entity (merchant,
     * displays): rebuild removes them. */
    public static final String TAG =
            "susu609_shop";
    private static final String SLOT_PREFIX =
            "susu609_shop/";
    private static final int FLAGS =
            Block.UPDATE_CLIENTS |
                    Block.UPDATE_KNOWN_SHAPE;
    private static final double REACH_SQR =
            6 * 6;

    /** Canonical layout, entrance south.
     * Row = z, column = x. */
    static final String[] LAYOUT = {
            "################",
            "#..............#",
            "#......M.......#",
            "#....RCCCCR....#",
            "#..............#",
            "#.W.W......I.I.#",
            "#..............#",
            "#.W.W......I.I.#",
            "#..............#",
            "#..........I.I.#",
            "#..............#",
            "#..............#",
            "#..............#",
            "#..............#",
            "#..............#",
            "#######EE#######"};
    static final int SIZE = 16;

    private DungeonShop() {
    }

    public enum Kind {RUNE, WEAPON, ITEM}

    // ================= Layout =================

    /** Canonical (x, z) -> local (x, z) in
     * the cell, for an entrance on 'side'
     * (S, N, E, W). */
    public static int[] rotate(int x, int z,
                               char side) {
        int m = SIZE - 1;
        return switch (side) {
            case 'N' -> new int[]{m - x, m - z};
            case 'E' -> new int[]{z, m - x};
            case 'W' -> new int[]{m - z, x};
            default -> new int[]{x, z};
        };
    }

    public static Rotation rotation(char side) {
        return switch (side) {
            case 'N' -> Rotation.CLOCKWISE_180;
            case 'E' -> Rotation.COUNTERCLOCKWISE_90;
            case 'W' -> Rotation.CLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Canonical cells of one symbol, in
     * row-major order (= slot order). */
    public static List<int[]> cellsOf(char c) {
        List<int[]> out = new ArrayList<>();
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++)
                if (LAYOUT[z].charAt(x) == c)
                    out.add(new int[]{x, z});
        return out;
    }

    /** Entrance side + corner of the grid
     * cell that holds the entrance. */
    record Anchor(char side, BlockPos corner) {
        BlockPos at(int x, int y, int z) {
            int[] r = rotate(x, z, side);
            return corner.offset(r[0], y, r[1]);
        }
    }

    static @Nullable Anchor anchor(
            DungeonLayout layout, Room room,
            BlockPos origin) {
        for (DungeonLayout.Exit ex :
                layout.exitsOf(room))
            for (Door d : layout.doors()) {
                if (d.a() != room.id() &&
                        d.b() != room.id() ||
                        (d.a() == room.id() ? d.b()
                                : d.a()) !=
                                ex.toRoom())
                    continue;
                int cx = d.cx() +
                        (ex.side() == 'W' ? 1 : 0);
                int cz = d.cz() +
                        (ex.side() == 'N' ? 1 : 0);
                return new Anchor(ex.side(),
                        new BlockPos(
                                origin.getX() +
                                        cx * RoomPreset.CELL,
                                origin.getY(),
                                origin.getZ() +
                                        cz * RoomPreset.CELL));
            }
        return null;
    }

    // ============== Merchandise ==============

    /** One offer. kind RUNE: runeId set,
     * stack = rune item (for display). */
    public static final class Offer {
        public final int slot;
        public final Kind kind;
        public final ItemStack stack;
        public final String runeId;
        public final int price;
        public boolean sold;
        /** Item display, label, hitbox. */
        public final UUID[] visuals =
                new UUID[3];

        public Offer(int slot, Kind kind,
                     ItemStack stack,
                     String runeId, int price) {
            this.slot = slot;
            this.kind = kind;
            this.stack = stack;
            this.runeId = runeId;
            this.price = price;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("slot", slot);
            t.putString("kind", kind.name());
            t.put("stack",
                    stack.save(new CompoundTag()));
            t.putString("rune", runeId);
            t.putInt("price", price);
            t.putBoolean("sold", sold);
            for (int i = 0; i < 3; i++)
                if (visuals[i] != null)
                    t.putUUID("v" + i, visuals[i]);
            return t;
        }

        static Offer load(CompoundTag t) {
            Offer o = new Offer(t.getInt("slot"),
                    Kind.valueOf(t.getString("kind")),
                    ItemStack.of(t.getCompound("stack")),
                    t.getString("rune"),
                    t.getInt("price"));
            o.sold = t.getBoolean("sold");
            for (int i = 0; i < 3; i++)
                if (t.hasUUID("v" + i))
                    o.visuals[i] = t.getUUID("v" + i);
            return o;
        }
    }

    /** Exactly 12 offers: 2 runes, 4
     * weapons, 6 items. Same seed + room ->
     * same offers. */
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
        for (RuneDefinition d : RuneRegistry.all())
            (d.effect().isStat() ? stat : ability)
                    .add(d);
        out.add(rune(0, pick(r, stat),
                r.nextRange(ShopPrices.STAT_RUNE_MIN,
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
                    Math.min(ShopPrices.gearRetail(w),
                            ShopPrices.WEAPON_MAX),
                    ShopPrices.WEAPON_MIN);
            out.add(new Offer(2 + i, Kind.WEAPON,
                    w, "", Math.max(price,
                    ShopPrices.gearBuyback(w) + 1)));
        }
        // Items: one per category.
        for (int c = 0; c < 6; c++)
            out.add(item(r, 6 + c, c));
        return out;
    }

    private static <T> T pick(WorldRandom r,
                              List<T> l) {
        return l.get(r.nextInt(l.size()));
    }

    private static Offer rune(int slot,
                              RuneDefinition d,
                              int price) {
        return new Offer(slot, Kind.RUNE,
                RuneItem.of(ModItemsRegistry.RUNE.get(),
                        d.id()), d.id(), price);
    }

    /** Floor 1 pool; wood is rare, iron
     * uncommon. */
    private static ItemStack weapon(
            WorldRandom r, int type) {
        Item[][] pool = {
                {Items.WOODEN_SWORD, Items.STONE_SWORD,
                        Items.STONE_SWORD, Items.IRON_SWORD},
                {Items.WOODEN_AXE, Items.STONE_AXE,
                        Items.STONE_AXE, Items.IRON_AXE},
                {Items.BOW}};
        return worn(r, new ItemStack(
                pick(r, List.of(pool[type]))));
    }

    /** 60-100 % durability left. */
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

    /** Price = count × cents / 100, rounded
     * up, kept in 1..4. */
    private static Offer stack(int slot,
                               ItemStack s,
                               int cents) {
        int p = (int) Math.ceil(
                s.getCount() * cents / 100.0);
        return new Offer(slot, Kind.ITEM, s, "",
                Math.max(1, Math.min(4, p)));
    }

    private static Offer item(WorldRandom r,
                              int slot, int cat) {
        return switch (cat) {
            case 0 -> switch (r.nextInt(3)) {
                case 0 -> stack(slot, new ItemStack(
                        Items.BREAD,
                        r.nextRange(2, 4)), 40);
                case 1 -> stack(slot, new ItemStack(
                        Items.APPLE,
                        r.nextRange(2, 4)), 35);
                default -> stack(slot, new ItemStack(
                        Items.COOKED_BEEF,
                        r.nextRange(1, 3)), 60);
            };
            case 1 -> switch (r.nextInt(3)) {
                case 0 -> stack(slot,
                        potion(Potions.HEALING), 300);
                case 1 -> stack(slot, potion(
                        Potions.REGENERATION), 300);
                default -> stack(slot, new ItemStack(
                        Items.MILK_BUCKET), 200);
            };
            case 2 -> stack(slot, new ItemStack(
                            Items.TORCH, r.nextRange(3, 5)),
                    ShopPrices.TORCH_RETAIL_CENTS);
            case 3 -> stack(slot, new ItemStack(
                    Items.ARROW,
                    r.nextRange(8, 16)), 12);
            case 4 -> {
                ItemStack s = worn(r, new ItemStack(
                        pick(r, List.of(Items.SHIELD,
                                Items.LEATHER_HELMET,
                                Items.LEATHER_CHESTPLATE,
                                Items.CHAINMAIL_HELMET))));
                int p = Math.min(4,
                        ShopPrices.gearRetail(s));
                yield new Offer(slot, Kind.ITEM, s,
                        "", Math.max(p,
                        ShopPrices.gearBuyback(s) + 1));
            }
            default -> switch (r.nextInt(3)) {
                case 0 -> stack(slot,
                        potion(Potions.SWIFTNESS), 200);
                case 1 -> stack(slot, potion(
                        Potions.NIGHT_VISION), 200);
                default -> stack(slot,
                        potion(Potions.STRENGTH), 300);
            };
        };
    }

    // ================= Build =================

    /** Called once by DungeonBuilder for
     * Role.SHOP: blocks, merchant, offers. */
    public static void build(ServerLevel level,
                             DungeonLayout layout,
                             Room room,
                             BlockPos origin,
                             WorldRandom world) {
        Anchor a = anchor(layout, room, origin);
        if (a == null) return;
        decorate(level, a);
        spawnMerchant(level, a);
        List<Offer> offers = generate(world, room);
        List<int[]> cells = new ArrayList<>();
        cells.addAll(cellsOf('R'));
        cells.addAll(cellsOf('W'));
        cells.addAll(cellsOf('I'));
        String key = key(room);
        for (Offer o : offers) {
            int[] c = cells.get(o.slot);
            spawnVisuals(level, a.at(c[0], 0, c[1]),
                    key, o);
        }
        Data.get(level).put(key, offers);
    }

    /** Rebuild: remove merchant + visuals
     * in the area and forget all offers. */
    public static void clear(ServerLevel level,
                             net.minecraft.world.phys.AABB area) {
        level.getEntitiesOfClass(Entity.class,
                        area,
                        e -> e.getTags().contains(TAG))
                .forEach(Entity::discard);
        Data.get(level).clear();
    }

    public static String key(Room room) {
        return room.cx() + "_" + room.cz();
    }

    private static void decorate(
            ServerLevel level, Anchor a) {
        Rotation rot = rotation(a.side());
        BlockState planks =
                Blocks.SPRUCE_PLANKS.defaultBlockState();
        for (int x = 1; x < SIZE - 1; x++)
            for (int z = 1; z < SIZE - 1; z++)
                level.setBlock(a.at(x, 0, z), planks,
                        FLAGS);
        BlockState counter = Blocks.SPRUCE_STAIRS
                .defaultBlockState()
                .setValue(StairBlock.FACING,
                        Direction.NORTH)
                .setValue(StairBlock.HALF, Half.TOP)
                .rotate(rot);
        BlockState shelf = Blocks.SPRUCE_STAIRS
                .defaultBlockState()
                .setValue(StairBlock.FACING,
                        Direction.WEST)
                .setValue(StairBlock.HALF, Half.TOP)
                .rotate(rot);
        BlockState barrel = Blocks.BARREL
                .defaultBlockState()
                .setValue(BarrelBlock.FACING,
                        Direction.UP);
        for (int[] c : cellsOf('C'))
            level.setBlock(a.at(c[0], 1, c[1]),
                    counter, FLAGS);
        for (int[] c : cellsOf('R')) {
            level.setBlock(a.at(c[0], 1, c[1]),
                    Blocks.CHISELED_STONE_BRICKS
                            .defaultBlockState(), FLAGS);
            // Invisible light above the rune.
            level.setBlock(a.at(c[0], 3, c[1]),
                    Blocks.LIGHT.defaultBlockState()
                            .setValue(LightBlock.LEVEL,
                                    12), FLAGS);
        }
        for (int[] c : cellsOf('W'))
            level.setBlock(a.at(c[0], 1, c[1]),
                    Blocks.SPRUCE_FENCE
                            .defaultBlockState(), FLAGS);
        for (int[] c : cellsOf('I'))
            level.setBlock(a.at(c[0], 1, c[1]),
                    c[0] == 11 ? barrel : shelf, FLAGS);
        // Back wall behind the merchant:
        // barrels and bookshelves.
        for (int x = 4; x <= 11; x++)
            level.setBlock(a.at(x, 1, 1),
                    x % 2 == 0 ? barrel :
                            Blocks.BOOKSHELF
                                    .defaultBlockState(),
                    FLAGS);
        // Lanterns on fence posts in the
        // corners, away from the entrance.
        for (int[] c : new int[][]{{1, 1},
                {14, 1}, {1, 9}, {14, 9}}) {
            level.setBlock(a.at(c[0], 1, c[1]),
                    Blocks.SPRUCE_FENCE
                            .defaultBlockState(), FLAGS);
            level.setBlock(a.at(c[0], 2, c[1]),
                    Blocks.LANTERN.defaultBlockState(),
                    FLAGS);
        }
    }

    private static void spawnMerchant(
            ServerLevel level, Anchor a) {
        MerchantEntity m =
                ModEntitiesRegistry.MERCHANT.get()
                        .create(level);
        if (m == null) return;
        int[] c = cellsOf('M').get(0);
        BlockPos p = a.at(c[0], 1, c[1]);
        // Canonical merchant faces south
        // (yaw 0) toward the entrance.
        float yaw = rotation(a.side())
                .rotate(0, 4) * 90F;
        m.moveTo(p.getX() + 0.5, p.getY(),
                p.getZ() + 0.5, yaw, 0F);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.addTag(TAG);
        level.addFreshEntity(m);
    }

    /** Item display + label + hitbox above
     * the block at pos (y = floor). */
    public static void spawnVisuals(ServerLevel level,
                             BlockPos pos,
                             String key,
                             Offer o) {
        double x = pos.getX() + 0.5,
                z = pos.getZ() + 0.5,
                top = pos.getY() + 2;
        Display.ItemDisplay item =
                EntityType.ITEM_DISPLAY.create(level);
        Display.TextDisplay label =
                EntityType.TEXT_DISPLAY.create(level);
        Interaction hit =
                EntityType.INTERACTION.create(level);
        if (item == null || label == null ||
                hit == null) return;
        // 1.20.1 Display setters are private:
        // load NBT, same format as /summon.
        CompoundTag t = item.saveWithoutId(
                new CompoundTag());
        t.put("item", o.stack.save(
                new CompoundTag()));
        t.putString("billboard", "vertical");
        t.putString("item_display", "fixed");
        t.put("transformation", scale(0.6F));
        if (o.kind == Kind.RUNE) {
            CompoundTag light = new CompoundTag();
            light.putInt("sky", 15);
            light.putInt("block", 15);
            t.put("brightness", light);
        }
        item.load(t);
        item.setPos(x, top + 0.35, z);

        CompoundTag l = label.saveWithoutId(
                new CompoundTag());
        l.putString("text",
                Component.Serializer.toJson(
                        describe(o)));
        l.putString("billboard", "center");
        l.put("transformation", scale(0.5F));
        label.load(l);
        label.setPos(x, top + 0.8, z);

        CompoundTag h = hit.saveWithoutId(
                new CompoundTag());
        h.putFloat("width", 0.8F);
        h.putFloat("height", 0.9F);
        hit.load(h);
        hit.setPos(x, top, z);
        hit.addTag(SLOT_PREFIX + key + "/" +
                o.slot);

        Entity[] all = {item, label, hit};
        for (int i = 0; i < 3; i++) {
            all[i].addTag(TAG);
            level.addFreshEntity(all[i]);
            o.visuals[i] = all[i].getUUID();
        }
    }

    private static CompoundTag scale(float s) {
        CompoundTag t = new CompoundTag();
        t.put("left_rotation", floats(0, 0, 0, 1));
        t.put("right_rotation", floats(0, 0, 0, 1));
        t.put("translation", floats(0, 0, 0));
        t.put("scale", floats(s, s, s));
        return t;
    }

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v)
            l.add(net.minecraft.nbt.FloatTag
                    .valueOf(f));
        return l;
    }

    /** Label: name ×count, price,
     * durability, rune text. */
    public static Component describe(Offer o) {
        MutableComponent c = Component.empty()
                .append(o.stack.getHoverName());
        if (o.stack.getCount() > 1)
            c.append(" ×" + o.stack.getCount());
        c.append(Component.literal("\n" + o.price +
                        " G")
                .withStyle(ChatFormatting.GOLD));
        if (o.stack.isDamageableItem())
            c.append(Component.literal("\n").append(
                    Component.translatable(
                    "shop.susu609.durability",
                    Math.round(100 *
                            ShopPrices.durability(
                                    o.stack))))
                    .withStyle(ChatFormatting.GRAY));
        RuneDefinition d =
                RuneRegistry.get(o.runeId);
        if (d != null)
            c.append(Component.literal("\n").append(
                            Component.translatableWithFallback(
                                    "rune." + Susu609Mod.MODID +
                                            "." + d.id() + ".tooltip",
                                    RuneDescriber.describe(d,
                                            false)))
                    .withStyle(ChatFormatting.AQUA));
        return c;
    }

    // ================ Purchase ================

    /** Right click (MAIN hand only) on a
     * shop hitbox. Cancelled on both sides
     * so vanilla does nothing else. */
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
        if (e.getHand() != InteractionHand.MAIN_HAND ||
                !(e.getEntity() instanceof
                        ServerPlayer p)) return;
        String[] parts = tag.substring(
                SLOT_PREFIX.length()).split("/");
        buy(p, hit, parts[0],
                Integer.parseInt(parts[1]));
    }

    private static @Nullable String slotTag(
            Entity e) {
        for (String t : e.getTags())
            if (t.startsWith(SLOT_PREFIX)) return t;
        return null;
    }

    public enum BuyResult {
        BOUGHT, NO_OFFER, TOO_FAR, NO_GOLD,
        OWNED, FULL
    }

    /** One server transaction. Checks
     * first, then pay + deliver, then mark
     * sold. Nothing is taken on failure. */
    public static BuyResult buy(ServerPlayer p,
                                Entity near,
                                String key,
                                int slot) {
        ServerLevel level = p.serverLevel();
        Data data = Data.get(level);
        Offer o = data.offer(key, slot);
        BuyResult res;
        if (o == null || o.sold)
            res = BuyResult.NO_OFFER;
        else if (!p.isAlive() || p.isSpectator() ||
                p.distanceToSqr(near) > REACH_SQR)
            res = BuyResult.TOO_FAR;
        else if (gold(p.getInventory()) < o.price)
            res = BuyResult.NO_GOLD;
        else if (o.kind == Kind.RUNE &&
                PlayerRunes.get(p).contains(o.runeId))
            res = BuyResult.OWNED;
        else if (o.kind != Kind.RUNE &&
                !fits(p.getInventory(), o.stack))
            res = BuyResult.FULL;
        else res = BuyResult.BOUGHT;
        if (res != BuyResult.BOUGHT) {
            p.displayClientMessage(message(res, o), true);
            return res;
        }
        // Deliver first for runes: add() can
        // still refuse; then nothing is paid.
        if (o.kind == Kind.RUNE &&
                PlayerRunes.add(p, o.runeId) !=
                        PlayerRunes.AddResult.ADDED) {
            p.displayClientMessage(message(BuyResult.OWNED, o),
                    true);
            return BuyResult.OWNED;
        }
        takeGold(p.getInventory(), o.price);
        if (o.kind != Kind.RUNE)
            p.getInventory().add(o.stack.copy());
        o.sold = true;
        data.setDirty();
        for (UUID id : o.visuals) {
            Entity v = id == null ? null :
                    level.getEntity(id);
            if (v != null) v.discard();
        }
        p.containerMenu.broadcastChanges();
        level.playSound(null, near.blockPosition(),
                SoundEvents.VILLAGER_YES,
                SoundSource.NEUTRAL, 1F, 1F);
        level.playSound(null, near.blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.6F, 1.4F);
        return res;
    }

    private static Component message(BuyResult r,
                                     @Nullable Offer o) {
        String k = "shop.susu609.buy.";
        return switch (r) {
            case NO_OFFER ->
                    Component.translatable(k + "sold");
            case TOO_FAR ->
                    Component.translatable(k + "too_far");
            case NO_GOLD -> Component.translatable(
                    k + "no_gold", o == null ? 0 :
                            o.price);
            case OWNED ->
                    Component.translatable(k + "owned");
            case FULL ->
                    Component.translatable(k + "full");
            case BOUGHT -> Component.empty();
        };
    }

    public static int gold(Inventory inv) {
        return inv.countItem(ShopPrices.CURRENCY);
    }

    static void takeGold(Inventory inv,
                         int amount) {
        for (int i = 0; i < inv.getContainerSize() &&
                amount > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ShopPrices.CURRENCY)) continue;
            int n = Math.min(amount, s.getCount());
            s.shrink(n);
            amount -= n;
        }
    }

    /** Room for the whole stack in the 36
     * main slots (merge first, then empty). */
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
            if (room >= s.getCount()) return true;
        }
        return false;
    }

    // ============== Persistence ==============

    /** data/susu609_shop.dat: offers per
     * shop room. Cleared on rebuild. */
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

        public static Data load(CompoundTag tag) {
            Data d = new Data();
            for (String k : tag.getAllKeys()) {
                List<Offer> l = new ArrayList<>();
                for (Tag t : tag.getList(k,
                        Tag.TAG_COMPOUND))
                    l.add(Offer.load((CompoundTag) t));
                d.shops.put(k, l);
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            shops.forEach((k, l) -> {
                ListTag list = new ListTag();
                for (Offer o : l) list.add(o.save());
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
