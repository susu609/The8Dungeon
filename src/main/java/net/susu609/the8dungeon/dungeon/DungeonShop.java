package net.susu609.the8dungeon.dungeon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Door;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.apache.commons.lang3.math.NumberUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shop room: layout, merchant and the
 * displays of its offers.
 * <p>
 * Source of truth: {@link ShopOffers.Data}.
 * Buying: {@link ShopPurchase}.
 * Blocks: {@link ShopDecor}.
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
    /** Board of a wall sign: middle of its
     * text and distance from the wall. */
    private static final double BOARD_Y = 0.42,
            BOARD_FRONT = 0.16;
    private static final String PRICE_KEY =
            "shop.susu609.price";

    /** Canonical layout, entrance south.
     * Row = z, column = x. The two rows of
     * stands (I) are shifted so that their
     * prices do not line up from the
     * entrance. */
    static final String[] LAYOUT = {
            "################",
            "#..............#",
            "#W.....M.......#",
            "#....RLCCLR....#",
            "#W.............#",
            "#..........I...#",
            "#W.............#",
            "#..........I...#",
            "#W...........I.#",
            "#..........I...#",
            "#............I.#",
            "#..............#",
            "#............I.#",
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
        ShopDecor.place(level, a,
                world.fork("shop_decor")
                        .at(room.cx(), room.cz()));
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
        for (Kind kind : Kind.values())
            cells.addAll(cellsOf(kind.symbol));
        int[] c = cells.get(o.slot);
        spawnVisuals(level, a.at(c[0], 0, c[1]),
                a.side(), key, o);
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

    private static void spawnMerchant(
            ServerLevel level, Anchor a) {
        MerchantEntity m =
                ModEntitiesRegistry.MERCHANT.get()
                        .create(level);
        if (m == null) return;
        int[] c = cellsOf('M').get(0);
        // Middle of the counter = between two
        // cells, on the slab behind it.
        Vec3 at = Vec3.atBottomCenterOf(
                        a.at(c[0], 1, c[1]))
                .add(offset(a.side(),
                        Direction.EAST, 0.5))
                .add(0, 0.5, 0);
        float yaw = yaw(a.side(),
                Direction.SOUTH);
        m.moveTo(at.x, at.y, at.z, yaw, 0F);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.addTag(TAG);
        level.addFreshEntity(m);
    }

    /** Canonical direction -> yaw / offset
     * in the world. */
    private static float yaw(char side,
                             Direction d) {
        return rotation(side).rotate(d).toYRot();
    }

    private static Vec3 offset(char side,
                               Direction d,
                               double length) {
        return Vec3.atLowerCornerOf(rotation(side)
                .rotate(d).getNormal())
                .scale(length);
    }

    /** Side of its stand that carries the price
     * board (canonical): rack and stands face
     * the aisle, the counter the entrance. */
    static Direction boardSide(Kind kind) {
        return switch (kind) {
            case WEAPON -> Direction.EAST;
            case ITEM -> Direction.WEST;
            case RUNE, RELIC -> Direction.SOUTH;
        };
    }

    /** Item display + hitbox on the block at pos
     * (y = floor), price on the board at its
     * front. */
    public static void spawnVisuals(ServerLevel level,
                             BlockPos pos,
                             char side,
                             String key,
                             Offer o) {
        if (o.kind == Kind.WEAPON)
            spawnOnRack(level, pos, side, key, o);
        else spawnOnStand(level, pos, side, key, o);
    }

    private static void spawnOnStand(
            ServerLevel level, BlockPos pos,
            char side, String key, Offer o) {
        Vec3 top = Vec3.atBottomCenterOf(pos)
                .add(0, 2, 0);
        CompoundTag item = new CompoundTag();
        item.putString("billboard", "vertical");
        item.put("transformation", scale(0.6F));
        if (o.kind == Kind.RUNE) {
            CompoundTag light = new CompoundTag();
            light.putInt("sky", 15);
            light.putInt("block", 15);
            item.put("brightness", light);
        }
        spawn(level, pos, side, key, o, item,
                top.add(0, 0.35, 0), 0F, top);
    }

    /** A weapon hangs flat on the board of its
     * bay. */
    private static void spawnOnRack(
            ServerLevel level, BlockPos pos,
            char side, String key, Offer o) {
        Vec3 bay = Vec3.atBottomCenterOf(pos)
                .add(0, 2, 0);
        CompoundTag item = new CompoundTag();
        item.putString("billboard", "fixed");
        item.put("transformation", scale(1F));
        spawn(level, pos, side, key, o, item,
                bay.add(0, 0.5, 0)
                        .add(offset(side,
                                Direction.WEST, 0.2)),
                yaw(side, Direction.EAST), bay);
    }

    /** The three entities of one offer. */
    private static void spawn(
            ServerLevel level, BlockPos pos,
            char side, String key, Offer o,
            CompoundTag itemLook, Vec3 itemAt,
            float itemYaw, Vec3 hitAt) {
        itemLook.put("item", o.stack.save(
                new CompoundTag()));
        itemLook.putString("item_display", "fixed");
        Entity item = create(level,
                EntityType.ITEM_DISPLAY, itemLook,
                itemAt, itemYaw);

        Direction front = boardSide(o.kind);
        CompoundTag text = boardText(
                Component.translatable(PRICE_KEY,
                        o.price));
        text.putString("billboard", "fixed");
        text.putInt("background", 0);
        text.put("transformation", scale(1F));
        Entity label = create(level,
                EntityType.TEXT_DISPLAY, text,
                Vec3.atBottomCenterOf(pos)
                        .add(0, 1 + BOARD_Y, 0)
                        .add(offset(side, front,
                                0.5 + BOARD_FRONT)),
                yaw(side, front));

        CompoundTag box = new CompoundTag();
        box.putFloat("width", 0.8F);
        box.putFloat("height", 0.9F);
        Entity hit = create(level,
                EntityType.INTERACTION, box,
                hitAt, 0F);
        if (item == null || label == null ||
                hit == null) return;
        // Synced to clients, unlike tags:
        // ShopOfferOverlay reads it.
        hit.setCustomName(price(o));
        hit.addTag(SLOT_PREFIX + key + "/" +
                o.slot);

        Entity[] all = {item, label, hit};
        for (int i = 0; i < 3; i++) {
            all[i].addTag(TAG);
            level.addFreshEntity(all[i]);
            o.visuals[i] = all[i].getUUID();
        }
    }

    /** 1.20.1 Display setters are private: load
     * NBT, same format as /summon. */
    private static @Nullable Entity create(
            ServerLevel level, EntityType<?> type,
            CompoundTag look, Vec3 at, float yaw) {
        Entity e = type.create(level);
        if (e == null) return null;
        e.load(e.saveWithoutId(new CompoundTag())
                .merge(look));
        e.moveTo(at.x, at.y, at.z, yaw, 0F);
        return e;
    }

    private static CompoundTag boardText(
            Component text) {
        CompoundTag t = new CompoundTag();
        t.putString("text",
                Component.Serializer.toJson(
                        text.copy().withStyle(
                                ChatFormatting.BLACK)));
        return t;
    }

    /** Item and hitbox go, the board says
     * "sold". */
    static void showSold(ServerLevel level,
                         Offer o) {
        for (int i : new int[]{0, 2}) {
            Entity e = o.visuals[i] == null ? null :
                    level.getEntity(o.visuals[i]);
            if (e != null) e.discard();
        }
        Entity label = o.visuals[1] == null ? null :
                level.getEntity(o.visuals[1]);
        if (label != null)
            label.load(label.saveWithoutId(
                    new CompoundTag()).merge(
                    boardText(Component.translatable(
                            "shop.susu609.sold"))));
    }

    /** Display, label and hitbox go (another
     * offer takes the place). */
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

    /** The offers of the shop at this place,
     * null if there is none. */
    public static @Nullable Stock stockAt(
            ServerLevel level, BlockPos pos) {
        DungeonView view = DungeonView.of(level);
        Room room = view == null ? null :
                view.roomAtChunk(pos.getX() >> 4,
                        pos.getZ() >> 4);
        if (room == null) return null;
        List<Offer> offers = ShopOffers.Data
                .get(level).offers(key(room));
        return offers == null ? null :
                new Stock(key(room), offers);
    }

    /** Key of a shop and its live offers. */
    public record Stock(String key,
                        List<Offer> offers) {
    }

    /** Name of the hitbox. */
    static Component price(Offer o) {
        return Component.translatable(PRICE_KEY,
                        o.price)
                .withStyle(ChatFormatting.GOLD);
    }

    /** Price in the name of a hitbox, 0 if it is
     * no offer. */
    public static int priceOf(
            @Nullable Component name) {
        if (name == null ||
                !(name.getContents() instanceof
                        TranslatableContents t) ||
                !t.getKey().equals(PRICE_KEY) ||
                t.getArgs().length != 1) return 0;
        // A number here, text after the network.
        Object arg = t.getArgs()[0];
        String text = arg instanceof Component c ?
                c.getString() : arg.toString();
        return NumberUtils.toInt(text);
    }
}
