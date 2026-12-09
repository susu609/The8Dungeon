package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.ChestRewards;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity.State;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity.Variant;

import java.util.List;
import java.util.UUID;

/**
 * Reward chest GameTests. Run:
 * sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class ChestGameTests {

    private static final int SEEDS = 300;

    private static ServerPlayer player(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(),
                        "chest-test"));
        net.minecraft.network.Connection c =
                new net.minecraft.network.Connection(
                        net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(
                c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static ChestEntity chest(
            GameTestHelper h, long seed,
            Variant v) {
        Vec3 c = h.absoluteVec(
                new Vec3(2.5, 1, 2.5));
        return ChestRewards.spawn(h.getLevel(),
                c.x, c.y, c.z, 0F, seed, v);
    }

    private static String key(
            List<ItemStack> items) {
        StringBuilder b = new StringBuilder();
        for (ItemStack s : items)
            b.append(s.save(new CompoundTag()))
                    .append(';');
        return b.toString();
    }

    private static List<ItemStack> roll(
            GameTestHelper h, long seed,
            Variant v, float luck) {
        return ChestRewards.roll(h.getLevel(),
                seed, v, luck);
    }

    @GameTest(template = "empty")
    public static void sameSeedSameRewards(
            GameTestHelper h) {
        for (long s = -5; s < 60; s++)
            for (float luck : new float[]{-5, 0,
                    7})
                if (!key(roll(h, s,
                        Variant.BONUS,
                        luck)).equals(
                        key(roll(h, s,
                                Variant.BONUS,
                                luck))))
                    h.fail("seed " + s +
                            " not " +
                            "deterministic");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unrelatedRngDoesNotMatter(
            GameTestHelper h) {
        String before = key(roll(h, 42L,
                Variant.NATURAL, 0));
        for (int i = 0; i < 100; i++)
            h.getLevel().random.nextLong();
        new WorldRandom(42L).fork("chest")
                .nextLong();
        if (!before.equals(key(roll(h, 42L,
                Variant.NATURAL, 0))))
            h.fail("level random changed loot");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void openingOrderDoesNotMatter(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        ChestEntity a1 = chest(h, 11L,
                Variant.NATURAL);
        ChestEntity b1 = chest(h, 22L,
                Variant.NATURAL);
        a1.open(p);
        b1.open(p);
        ChestEntity b2 = chest(h, 22L,
                Variant.NATURAL);
        ChestEntity a2 = chest(h, 11L,
                Variant.NATURAL);
        b2.open(p);
        a2.open(p);
        if (!key(a1.pendingRewards()).equals(
                key(a2.pendingRewards())) ||
                !key(b1.pendingRewards()).equals(
                        key(b2.pendingRewards())))
            h.fail("opening order changed " +
                    "loot");
        List.of(a1, b1, a2, b2)
                .forEach(e -> e.discard());
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyChestHasRewardsMaxOneWeapon(
            GameTestHelper h) {
        for (Variant v : Variant.values())
            for (float luck : new float[]{-5, 0,
                    15, 95})
                for (long s = 0; s < SEEDS;
                     s++) {
                    List<ItemStack> r =
                            roll(h, s, v, luck);
                    int min = v == Variant.BONUS
                            ? 3 : 2;
                    if (r.size() < min)
                        h.fail("chest " + s +
                                " " + v
                                + " gave " +
                                r.size());
                    long weapons = r.stream()
                            .filter(ChestRewards::isWeapon)
                            .count();
                    if (weapons > 1)
                        h.fail("chest " + s +
                                " has " +
                                weapons +
                                " weapons");
                    for (ItemStack w : r) {
                        if (!w.isDamageableItem())
                            continue;
                        int max =
                                w.getMaxDamage();
                        int left = max -
                                w.getDamageValue();
                        if (left < 1 ||
                                left <
                                        Math.ceil(
                                                max *
                                                        0.10)
                                ||
                                left > Math.max(
                                        Math.ceil(
                                                max *
                                                        0.10),
                                        Math.floor(
                                                max *
                                                        0.25)))
                            h.fail(w +
                                    " durability " +
                                    left + "/" +
                                    max);
                    }
                }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void luckChangesWeights(
            GameTestHelper h) {
        int[] low = count(h, -5), mid = count(h,
                0), high = count(h, 15);
        // [bread, gold, potion, weapon]
        if (low[3] != 0)
            h.fail("weapon at weight 0: " +
                    low[3]);
        if (!(low[0] > mid[0] &&
                mid[0] > high[0]))
            h.fail("bread should drop with " +
                    "luck");
        if (!(high[2] > mid[2] &&
                high[3] > mid[3]))
            h.fail("potion/weapon should rise");
        // Clamp: LCK 100 rolls like LCK 20.
        if (!key(roll(h, 7L, Variant.BONUS, 95))
                .equals(key(roll(h, 7L,
                        Variant.BONUS, 15))))
            h.fail("luck not clamped");
        h.succeed();
    }

    private static int[] count(GameTestHelper h,
                               float luck) {
        int[] c = new int[4];
        for (long s = 0; s < SEEDS; s++)
            for (ItemStack i : roll(h, s,
                    Variant.NATURAL, luck)) {
                if (i.is(Items.BREAD)) c[0]++;
                else if (i.is(
                        Items.GOLD_NUGGET))
                    c[1]++;
                else if (i.is(Items.POTION))
                    c[2]++;
                else c[3]++;
            }
        return c;
    }

    @GameTest(template = "empty")
    public static void repeatedAndSimultaneousOpenOnce(
            GameTestHelper h) {
        ServerPlayer p1 = player(h), p2 =
                player(h);
        ChestEntity c = chest(h, 5L,
                Variant.BONUS);
        boolean first = c.open(p1);
        boolean second =
                c.open(p2);      // same tick
        boolean third = c.open(p1);
        if (!first || second || third)
            h.fail("opened more than once");
        int expected =
                c.pendingRewards().stream()
                        .mapToInt(
                                ItemStack::getCount)
                        .sum();
        h.runAfterDelay(15, () -> {
            c.open(p2);
            if (c.state() != State.OPENED)
                h.fail("state " + c.state());
            int got = h.getLevel()
                    .getEntitiesOfClass(
                            ItemEntity.class,
                            new AABB(
                                    c.blockPosition())
                                    .inflate(3))
                    .stream().mapToInt(e ->
                            e.getItem()
                                    .getCount())
                    .sum();
            if (got != expected)
                h.fail("items " + got + " != "
                        + expected);
            if (!c.pendingRewards().isEmpty())
                h.fail("pending not cleared");
            p1.discard();
            p2.discard();
            h.succeed();
        });
    }

    private static ChestEntity reload(
            GameTestHelper h, ChestEntity c) {
        CompoundTag tag = new CompoundTag();
        c.saveWithoutId(tag);
        c.discard();
        ChestEntity n =
                ModEntitiesRegistry.CHEST
                        .get()
                        .create(h.getLevel());
        n.load(tag);
        return n;
    }

    @GameTest(template = "empty")
    public static void reloadKeepsSeedAndState(
            GameTestHelper h) {
        ChestEntity closed = reload(h, chest(h,
                0L,
                Variant.BONUS));     // zero
        // is a valid seed
        if (!closed.hasLootSeed() ||
                closed.lootSeed() != 0L ||
                closed.state() !=
                        State.CLOSED ||
                closed.variant() !=
                        Variant.BONUS)
            h.fail("closed chest lost its " +
                    "seed");

        ServerPlayer p = player(h);
        ChestEntity opening = chest(h, 9L,
                Variant.NATURAL);
        opening.open(p);
        String rewards = key(
                opening.pendingRewards());
        opening.tick();
        opening.tick();
        ChestEntity back = reload(h, opening);
        if (back.state() != State.OPENING ||
                back.openTicks() != 2 ||
                !rewards.equals(key(
                        back.pendingRewards())))
            h.fail("opening chest lost " +
                    "pending");

        CompoundTag legacy = new CompoundTag();
        back.saveWithoutId(legacy);
        legacy.remove("ChestState");
        legacy.remove("Pending");
        legacy.putBoolean("Open", true);
        ChestEntity old =
                ModEntitiesRegistry.CHEST
                        .get()
                        .create(h.getLevel());
        old.load(legacy);
        if (old.state() != State.OPENED ||
                !old.pendingRewards()
                        .isEmpty() ||
                old.open(p))
            h.fail("opened chest can reopen");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bonusEvaluatedOncePersisted(
            GameTestHelper h) {
        DungeonSavedData d =
                new DungeonSavedData();
        d.set(123L);
        if (!d.markBonusEvaluated(4) ||
                d.markBonusEvaluated(4))
            h.fail("bonus evaluated twice");
        DungeonSavedData loaded =
                DungeonSavedData.load(
                        d.save(new CompoundTag()));
        if (loaded.markBonusEvaluated(4))
            h.fail("bonus flag not saved");
        if (ChestRewards.rollBonus(123L, 4) !=
                ChestRewards.rollBonus(123L, 4))
            h.fail("bonus roll not seeded");
        if (ChestRewards.seedFor(123L, "bonus",
                4, 0) ==
                ChestRewards.seedFor(123L,
                        "natural", 4, 0))
            h.fail("sources collide");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void manualChestFallbackSeed(
            GameTestHelper h) {
        ChestEntity c =
                ModEntitiesRegistry.CHEST
                        .get()
                        .create(h.getLevel());
        BlockPos pos = h.absolutePos(
                new BlockPos(1, 1, 1));
        c.moveTo(pos.getX() + 0.5, pos.getY(),
                pos.getZ() + 0.5);
        h.getLevel().addFreshEntity(c);
        ServerPlayer p = player(h);
        c.open(p);
        if (!c.hasLootSeed() || c.lootSeed() !=
                ChestRewards.fallbackSeed(
                        h.getLevel(), pos))
            h.fail("manual chest seed");
        c.discard();
        p.discard();
        h.succeed();
    }
}
