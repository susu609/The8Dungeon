package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonPots;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.init.ModItemsRegistry;

import java.util.UUID;

/**
 * GameTests for breakable dungeon pots. Run:
 * sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class PotGameTests {

    private static ServerPlayer player(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(),
                        "pot-test"));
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

    private static long items(GameTestHelper h,
                              net.minecraft.world.item.Item item) {
        AABB box = new AABB(h.absolutePos(
                BlockPos.ZERO)).inflate(6);
        return h.getLevel().getEntitiesOfClass(
                        ItemEntity.class, box,
                        e -> e.getItem().is(item))
                .size();
    }

    @GameTest(template = "empty")
    public static void potBreaksWithoutPotItem(
            GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1),
                pos = h.absolutePos(rel);
        h.setBlock(rel, Blocks.DECORATED_POT);
        ServerPlayer p = player(h);
        p.moveTo(pos.getX() + 2.5, pos.getY(),
                pos.getZ() + 0.5);
        p.gameMode.destroyBlock(pos);
        h.assertBlockPresent(Blocks.AIR, rel);
        if (items(h, Items.DECORATED_POT) +
                items(h, Items.BRICK) > 0)
            h.fail("vanilla pot drops leaked");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void otherBlocksStayProtected(
            GameTestHelper h) {
        BlockPos rel = new BlockPos(1, 1, 1),
                pos = h.absolutePos(rel);
        h.setBlock(rel, Blocks.STONE);
        ServerPlayer p = player(h);
        p.gameMode.destroyBlock(pos);
        h.assertBlockPresent(Blocks.STONE, rel);
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty",
            timeoutTicks = 200)
    public static void lootRatesAndLuck(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        LootTable table =
                level.getServer().getLootData()
                        .getLootTable(
                                DungeonPots.LOOT);
        int n = 20000;
        double empty0 =
                emptyShare(level, table, 0, n),
                empty10 =
                        emptyShare(level, table,
                                10, n);
        // Expected 45/98 = 0.459 at neutral
        // luck; more luck -> fewer empty rolls.
        if (Math.abs(empty0 - 45.0 / 98) > 0.02)
            h.fail("empty share at luck 0: " +
                    empty0);
        if (empty10 >= empty0 - 0.05)
            h.fail("luck does not reduce " +
                    "empty rolls: " +
                    empty10);
        h.succeed();
    }

    private static double emptyShare(
            ServerLevel level, LootTable table,
            float luck, int n) {
        int empty = 0;
        for (int i = 0; i < n; i++) {
            LootParams params =
                    new LootParams.Builder(
                            level)
                            .withParameter(
                                    LootContextParams.ORIGIN,
                                    Vec3.ZERO)
                            .withLuck(luck)
                            .create(LootContextParamSets.CHEST);
            var drops = table.getRandomItems(
                    params);
            for (ItemStack s : drops)
                if (s.is(
                        ModItemsRegistry.RUNE.get()))
                    throw new IllegalStateException(
                            "rune drop");
            if (drops.isEmpty()) empty++;
        }
        return empty / (double) n;
    }

    @GameTest(template = "empty",
            timeoutTicks = 200)
    public static void potSlimeStats(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Vec3 c = h.absoluteVec(
                new Vec3(2.5, 1, 2.5));
        DungeonPots.spawnSlime(level, c);
        Slime s = level.getEntitiesOfClass(
                        Slime.class, new AABB(
                                BlockPos.containing(
                                        c)).inflate(2))
                .get(0);
        h.assertTrue(s.getSize() == 1,
                "size " + s.getSize());
        h.assertTrue(s.getMaxHealth() == 4 &&
                        s.getHealth() == 4,
                "hp " + s.getHealth());
        h.assertTrue(s.getAttributeValue(
                        Attributes.ATTACK_DAMAGE) == 1,
                "damage");
        h.assertTrue(
                RoomTag.roomIdOf(s) == null,
                "pot slime must not belong to" +
                        " a room");
        level.getServer().setDifficulty(
                net.minecraft.world.Difficulty.NORMAL,
                true);   // peaceful zeroes
        // mob damage
        ServerPlayer p = player(h);
        // A fresh player is invulnerable for
        // 60 ticks after joining.
        h.runAfterDelay(65, () -> {
            p.moveTo(s.getX(), s.getY(),
                    s.getZ());
            float before = p.getHealth();
            s.playerTouch(
                    p);                               // tiny slimes only hurt here if the mixin allows it
            h.assertTrue(p.getHealth() < before,
                    "pot slime dealt no " +
                            "damage");
            s.hurt(level.damageSources()
                    .generic(), 100);
        });
        h.runAfterDelay(70, () -> {
            h.assertTrue(
                    level.getEntitiesOfClass(
                                    Slime.class,
                                    new AABB(
                                            BlockPos.containing(
                                                    c)).inflate(
                                            3)).stream()
                            .noneMatch(
                                    Slime::isAlive),
                    "split");
            h.assertTrue(items(h,
                            Items.SLIME_BALL) == 0,
                    "slime dropped loot");
            h.assertTrue(
                    level.getEntitiesOfClass(
                                    net.minecraft.world.entity.ExperienceOrb.class,
                                    new AABB(
                                            BlockPos.containing(
                                                    c)).inflate(
                                            4))
                            .isEmpty(),
                    "slime dropped xp");
            p.discard();
            h.succeed();
        });
    }
}
