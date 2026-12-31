package net.susu609.the8dungeon.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.susu609.the8dungeon.datagen.RuneDescriber;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Door;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shop room: layout, blocks, merchant and
 * the displays of its offers.
 * <p>
 * Source of truth: {@link ShopOffers.Data}.
 * Buying: {@link ShopPurchase}.
 * <p>
 * Display, label and hitbox entities only
 * point at an offer through a tag; they
 * never hold items.
 */
public final class DungeonShop {
    /** On every shop entity (merchant,
     * displays): rebuild removes them. */
    public static final String TAG =
            "susu609_shop";
    static final String SLOT_PREFIX =
            "susu609_shop/";
    private static final int FLAGS =
            Block.UPDATE_CLIENTS |
                    Block.UPDATE_KNOWN_SHAPE;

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
        List<Offer> offers =
                ShopOffers.generate(world,
                        room);
        String key = key(room);
        for (Offer o : offers)
            display(level, a, key, o);
        ShopOffers.Data.get(level)
                .put(key, offers);
    }

    /** Visuals on the block of the offer's
     * slot. */
    private static void display(
            ServerLevel level, Anchor a,
            String key, Offer o) {
        List<int[]> cells = new ArrayList<>();
        cells.addAll(cellsOf('R'));
        cells.addAll(cellsOf('W'));
        cells.addAll(cellsOf('I'));
        int[] c = cells.get(o.slot);
        spawnVisuals(level, a.at(c[0], 0, c[1]),
                key, o);
    }

    /**
     * Dice 6: every unsold Rune and Relic of
     * the shop becomes another one, for the
     * same price. Returns how many; 0 if the
     * room is no shop.
     */
    public static int reroll(ServerPlayer p,
                             DungeonView view,
                             Room room) {
        ServerLevel level = p.serverLevel();
        ShopOffers.Data data =
                ShopOffers.Data.get(level);
        List<Offer> offers =
                data.offers(key(room));
        Anchor a = anchor(view.layout(), room,
                view.origin());
        if (offers == null || a == null)
            return 0;
        List<Offer> next = new ArrayList<>();
        int rerolled = 0;
        for (Offer o : offers) {
            Offer other = o.sold ? null :
                    ShopOffers.reroll(p, o);
            next.add(other == null ? o : other);
            if (other == null) continue;
            removeVisuals(level, o);
            display(level, a, key(room), other);
            rerolled++;
        }
        if (rerolled > 0)
            data.put(key(room), next);
        return rerolled;
    }

    /** Rebuild: remove merchant + visuals
     * in the area and forget all offers. */
    public static void clear(ServerLevel level,
                             net.minecraft.world.phys.AABB area) {
        level.getEntitiesOfClass(Entity.class,
                        area,
                        e -> e.getTags().contains(TAG))
                .forEach(Entity::discard);
        ShopOffers.Data.get(level).clear();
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

    /**
     * Sold: display, label and hitbox go.
     */
    static void removeVisuals(ServerLevel level,
                              Offer o) {
        for (UUID id : o.visuals) {
            Entity v = id == null ? null :
                    level.getEntity(id);
            if (v != null) v.discard();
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

        if (d != null) {
            c.append(Component.literal("\n")
                    .append(RuneDescriber.describe(d))
                    .withStyle(ChatFormatting.AQUA));
        }
        return c;
    }
}
