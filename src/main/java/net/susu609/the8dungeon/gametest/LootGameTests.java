package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * GameTests for ownership-based room mob
 * loot. Run: sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class LootGameTests {

    /**
     * Spawns a room mob as DungeonBuilder does.
     */
    private static <T extends Mob> T room(
            GameTestHelper h,
            EntityType<T> type,
            RoomMob variant) {
        T mob = type.create(h.getLevel());
        variant.equip(mob);
        BlockPos p = h.absolutePos(
                new BlockPos(1, 1, 1));
        mob.moveTo(p.getX() + 0.5, p.getY(),
                p.getZ() + 0.5, 0F, 0F);
        mob.addTag("room_0");
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static List<ItemStack> drops(
            GameTestHelper h) {
        AABB box = new AABB(h.absolutePos(
                BlockPos.ZERO)).inflate(6);
        List<ItemStack> out = new ArrayList<>();
        for (ItemEntity e : h.getLevel()
                .getEntitiesOfClass(
                        ItemEntity.class, box))
            out.add(e.getItem());
        return out;
    }

    private static long count(
            List<ItemStack> drops,
            net.minecraft.world.item.Item item) {
        return drops.stream()
                .filter(s -> s.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static void assertOne(
            GameTestHelper h,
            List<ItemStack> drops,
            ItemStack expected) {
        long same = drops.stream().filter(s ->
                        ItemStack.matches(s,
                                expected))
                .count();
        if (same != 1 || count(drops,
                expected.getItem())
                != expected.getCount())
            h.fail("expected exactly " +
                    expected + " " +
                    expected.getTag() +
                    ", got " + drops);
    }

    private static void assertWorn(
            GameTestHelper h, ItemStack s) {
        int max = s.getMaxDamage();
        int left = max - s.getDamageValue();
        int lo = Math.max(1, Math.round(
                max * RoomMob.MIN_DURABILITY));
        int hi = Math.max(1, Math.round(
                max * RoomMob.MAX_DURABILITY));
        if (left < lo || left > hi)
            h.fail(s + " has " + left + "/" +
                    max + " left, want " + lo +
                    ".." + hi);
    }

    @GameTest(template = "empty")
    public static void emptySkeletonDropsNoGear(
            GameTestHelper h) {
        Mob m = room(h, EntityType.SKELETON,
                RoomMob.SKELETON_MELEE);
        m.setItemSlot(EquipmentSlot.MAINHAND,
                ItemStack.EMPTY);
        m.kill();
        List<ItemStack> d = drops(h);
        for (ItemStack s : d)
            if (!s.is(Items.BONE))
                h.fail("unexpected drop " + s);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void skeletonDropsItsOwnBow(
            GameTestHelper h) {
        Mob m = room(h, EntityType.SKELETON,
                RoomMob.SKELETON_ARCHER);
        ItemStack bow = m.getMainHandItem()
                .copy();
        assertWorn(h, bow);
        int arrows = m.getOffhandItem()
                .getCount();
        m.kill();   // environmental death
        List<ItemStack> d = drops(h);
        assertOne(h, d, bow);
        // owned ammo drops as-is
        if (count(d, Items.ARROW) != arrows)
            h.fail("arrows dropped: " +
                    count(d, Items.ARROW) +
                    " of " + arrows);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void generatedGearIsWorn(
            GameTestHelper h) {
        for (int i = 0; i < 50; i++) {
            Mob m = EntityType.SKELETON.create(
                    h.getLevel());
            RoomMob.SKELETON_ARCHER.equip(m);
            assertWorn(h, m.getMainHandItem());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pickedUpItemKeepsNbtUnderLooting(
            GameTestHelper h) {
        Mob m = room(h, EntityType.ZOMBIE,
                RoomMob.ZOMBIE);
        ItemStack sword = new ItemStack(
                Items.DIAMOND_SWORD);
        sword.enchant(Enchantments.SHARPNESS,
                3);
        sword.setHoverName(
                Component.literal(
                        "Lost Blade"));
        sword.setDamageValue(1000);
        sword.getOrCreateTag().putString(
                "susu609_test", "keep");
        m.setItemSlot(EquipmentSlot.MAINHAND,
                sword.copy());
        ItemStack helmet = new ItemStack(
                Items.IRON_HELMET);
        helmet.setDamageValue(17);
        m.setItemSlot(EquipmentSlot.HEAD,
                helmet.copy());
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(),
                        "loot-test"));
        p.setGameMode(GameType.SURVIVAL);
        ItemStack looting = new ItemStack(
                Items.STICK);
        looting.enchant(
                Enchantments.MOB_LOOTING, 3);
        p.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,
                looting);
        m.hurt(level.damageSources()
                .playerAttack(p), 1000F);
        List<ItemStack> d = drops(h);
        assertOne(h, d, sword);
        assertOne(h, d, helmet);
        if (count(d, Items.IRON_INGOT) +
                count(d, Items.CARROT) +
                count(d, Items.POTATO) > 0)
            h.fail("artificial zombie loot");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void graveKnightDropsAllGear(
            GameTestHelper h) {
        Mob m = room(h,
                ModEntitiesRegistry.GRAVE_KNIGHT.get(),
                RoomMob.GRAVE_KNIGHT);
        List<ItemStack> gear =
                new ArrayList<>();
        for (EquipmentSlot s :
                EquipmentSlot.values()) {
            ItemStack it = m.getItemBySlot(s);
            if (it.isEmpty()) continue;
            assertWorn(h, it);
            gear.add(it.copy());
        }
        if (gear.size() != 5)
            h.fail("knight gear " + gear);
        m.kill();
        List<ItemStack> d = drops(h);
        for (ItemStack g : gear)
            assertOne(h, d, g);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void reloadKeepsDurability(
            GameTestHelper h) {
        Mob m = ModEntitiesRegistry.GRAVE_KNIGHT
                .get().create(h.getLevel());
        RoomMob.GRAVE_KNIGHT.equip(m);
        CompoundTag tag = m.saveWithoutId(
                new CompoundTag());
        Mob copy = ModEntitiesRegistry
                .GRAVE_KNIGHT.get()
                .create(h.getLevel());
        copy.load(tag);
        for (EquipmentSlot s :
                EquipmentSlot.values())
            if (!ItemStack.matches(
                    m.getItemBySlot(s),
                    copy.getItemBySlot(s)))
                h.fail("slot " + s +
                        " changed on reload");
        if (!copy.getLootTable().equals(
                m.getLootTable()))
            h.fail("loot table lost");
        Mob sk = EntityType.SKELETON.create(
                h.getLevel());
        RoomMob.SKELETON_ARCHER.equip(sk);
        Mob sk2 = EntityType.SKELETON.create(
                h.getLevel());
        sk2.load(sk.saveWithoutId(
                new CompoundTag()));
        if (!sk2.getLootTable().getPath()
                .equals("entities/dungeon" +
                        "/skeleton"))
            h.fail("dungeon table lost: " +
                    sk2.getLootTable());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void endermanBlockDropsOnce(
            GameTestHelper h) {
        EnderMan m =
                room(h, EntityType.ENDERMAN,
                        RoomMob.ENDERMAN);
        m.setCarriedBlock(Blocks.DIRT
                .defaultBlockState());
        m.kill();
        if (count(drops(h), Items.DIRT) != 1)
            h.fail("dirt drops: " + drops(h));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void vanillaMobUnaffected(
            GameTestHelper h) {
        Mob m = EntityType.SKELETON.create(
                h.getLevel());
        if (!m.getLootTable().equals(
                EntityType.SKELETON
                        .getDefaultLootTable()))
            h.fail("vanilla table changed");
        ItemStack bow =
                new ItemStack(Items.BOW);
        m.setItemSlot(EquipmentSlot.MAINHAND,
                bow);
        if (m.getMainHandItem().getDamageValue()
                != 0)
            h.fail("vanilla gear worn");
        h.succeed();
    }

    /**
     * Regression: melee came back with a
     * stone sword.
     */
    @GameTest(template = "empty")
    public static void skeletonGearFollowsVariant(
            GameTestHelper h) {
        Mob melee = room(h, EntityType.SKELETON,
                RoomMob.SKELETON_MELEE);
        Mob archer =
                room(h, EntityType.SKELETON,
                        RoomMob.SKELETON_ARCHER);
        for (EquipmentSlot s :
                EquipmentSlot.values()) {
            if (!melee.getItemBySlot(s)
                    .isEmpty())
                h.fail("melee has " + s + " " +
                        melee.getItemBySlot(s));
            ItemStack a =
                    archer.getItemBySlot(s);
            boolean ok = switch (s) {
                case MAINHAND ->
                        a.is(Items.BOW);
                // limited ammo,
                // DungeonArcherGoal
                case OFFHAND ->
                        a.is(Items.ARROW);
                default -> a.isEmpty();
            };
            if (!ok)
                h.fail("archer has " + s + " " +
                        a);
        }
        h.succeed();
    }

    /**
     * Old gear on the entity is replaced,
     * not kept.
     */
    @GameTest(template = "empty")
    public static void equipReplacesExistingGear(
            GameTestHelper h) {
        Mob m = EntityType.SKELETON.create(
                h.getLevel());
        m.setItemSlot(EquipmentSlot.MAINHAND,
                new ItemStack(
                        Items.STONE_SWORD));
        m.setItemSlot(EquipmentSlot.HEAD,
                new ItemStack(
                        Items.IRON_HELMET));
        RoomMob.SKELETON_MELEE.equip(m);
        for (EquipmentSlot s :
                EquipmentSlot.values())
            if (!m.getItemBySlot(s).isEmpty())
                h.fail("kept " + s);
        h.succeed();
    }

    /**
     * Unarmed melee drops bones only.
     */
    @GameTest(template = "empty")
    public static void meleeSkeletonDropsNoSword(
            GameTestHelper h) {
        Mob m = room(h, EntityType.SKELETON,
                RoomMob.SKELETON_MELEE);
        m.kill();
        for (ItemStack s : drops(h))
            if (!s.is(Items.BONE))
                h.fail("unexpected drop " + s);
        h.succeed();
    }
}
