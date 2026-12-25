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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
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

    @GameTest(template = "empty", batch = "pot_slime",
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
                                        c)).inflate(2),
                        slime -> slime.getTags().contains(DungeonPots.SLIME_TAG))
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
        // Keep the subjects alive and isolated until spawn protection expires.
        s.setPersistenceRequired();
        ServerPlayer p = player(h);
        p.setGameMode(GameType.SPECTATOR);
        p.moveTo(c.add(0, 4, 0));
        h.runAfterDelay(65, () -> {
            h.assertTrue(s.isAlive() && s.isEffectiveAi() && p.isAlive(),
                    "contact damage fixture is not ready");
            s.moveTo(c);
            p.setGameMode(GameType.SURVIVAL);
            p.moveTo(c.add(0.1, 0, 0));
            p.invulnerableTime = 0; // Do not measure an unrelated previous hit cooldown.
            h.assertTrue(s.hasLineOfSight(p), "contact damage fixture has no line of sight");
            float before = p.getHealth();
            s.playerTouch(
                    p);                               // tiny slimes only hurt here if the mixin allows it
            h.assertTrue(p.getHealth() < before,
                    "pot slime dealt no " +
                            "damage");
            // Verify that the registered Forge hook cancels this exact entity's
            // experience event, independently of unrelated nearby experience orbs.
            h.assertTrue(MinecraftForge.EVENT_BUS.post(
                            new LivingExperienceDropEvent(s, p, 1)),
                    "pot slime experience event was not canceled");
            // Attribute the kill to a player so the experience-drop path is exercised.
            // Fix the death location and move the player away before checking the drops.
            s.moveTo(c);
            h.assertTrue(s.hurt(level.damageSources().playerAttack(p), 100F)
                            && s.isDeadOrDying(),
                    "pot slime did not die from player attack");
            p.moveTo(c.add(0, 12, 0));
            p.setGameMode(GameType.SPECTATOR);
        });
        // Wait for the complete vanilla death animation before checking for drops.
        h.runAfterDelay(90, () -> {
            h.assertTrue(s.isRemoved(), "slime death not finished");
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
            level.getServer().getPlayerList().remove(p);
            h.succeed();
        });
    }

    // ---------- Vegetation ----------

    private static final int QUIET =
            net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                    |
                    net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
    private static final net.minecraft.world.level.block.Block[]
            PLANTS = {
            Blocks.GRASS, Blocks.TALL_GRASS,
            Blocks.BROWN_MUSHROOM,
            Blocks.RED_MUSHROOM};

    /**
     * Absolute position on the dungeon floor
     * level (plants stand at FLOOR_Y + 1).
     */
    private static BlockPos floor(
            GameTestHelper h, int dx, int dz) {
        BlockPos o =
                h.absolutePos(BlockPos.ZERO);
        return new BlockPos(o.getX() + dx,
                net.susu609.the8dungeon.dungeon.DungeonBuilder.FLOOR_Y,
                o.getZ() + dz);
    }

    private static void plant(ServerLevel level,
                              BlockPos ground,
                              net.minecraft.world.level.block.state.BlockState state) {
        level.setBlock(ground,
                Blocks.STONE.defaultBlockState(),
                3);
        level.setBlock(ground.above(2),
                Blocks.AIR.defaultBlockState(),
                3);
        if (state.is(Blocks.TALL_GRASS)) {
            level.setBlock(ground.above(),
                    state.setValue(
                            net.minecraft.world.level.block.DoublePlantBlock.HALF,
                            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER),
                    QUIET);
            level.setBlock(ground.above(2),
                    state.setValue(
                            net.minecraft.world.level.block.DoublePlantBlock.HALF,
                            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),
                    QUIET);
        } else {
            level.setBlock(ground.above(),
                    state, QUIET);
        }
    }

    @GameTest(template = "empty")
    public static void plantsSurviveUpdatesOnDungeonFloor(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int i = 0; i < PLANTS.length;
             i++) {
            BlockPos g = floor(h, 1 + i * 2, 1);
            plant(level, g,
                    PLANTS[i].defaultBlockState());
            // Bright light right next to it
            // (mushrooms normally die at
            // light >= 13) and real
            // neighbour updates.
            level.setBlock(g.above().north(),
                    Blocks.GLOWSTONE.defaultBlockState(),
                    3);
            level.setBlock(g.above().south(),
                    Blocks.STONE.defaultBlockState(),
                    3);
            level.setBlock(g.above().south(),
                    Blocks.AIR.defaultBlockState(),
                    3);
            level.setBlock(g.above(2).east(),
                    Blocks.STONE.defaultBlockState(),
                    3);
            level.setBlock(g.above(2).east(),
                    Blocks.AIR.defaultBlockState(),
                    3);
        }
        h.runAfterDelay(5, () -> {
            for (int i = 0; i < PLANTS.length;
                 i++) {
                BlockPos p = floor(h, 1 + i * 2,
                        1).above();
                var state =
                        level.getBlockState(p);
                h.assertTrue(
                        state.is(PLANTS[i]),
                        PLANTS[i] +
                                " was removed" +
                                " by an " +
                                "update");
                h.assertTrue(
                        state.canSurvive(level,
                                p), PLANTS[i] +
                                " canSurvive " +
                                "false");
                if (PLANTS[i] ==
                        Blocks.TALL_GRASS)
                    h.assertTrue(
                            level.getBlockState(
                                            p.above())
                                    .is(Blocks.TALL_GRASS),
                            "upper half lost");
            }
            // Scope: on stone outside the
            // dungeon floor level, vanilla
            // rules still apply.
            BlockPos high =
                    floor(h, 1, 3).above(5);
            level.setBlock(high,
                    Blocks.STONE.defaultBlockState(),
                    3);
            h.assertTrue(
                    !Blocks.GRASS.defaultBlockState()
                            .canSurvive(level,
                                    high.above()),
                    "grass now survives on " +
                            "any stone");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void dungeonMushroomsDoNotSpread(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = floor(h, 3, 3);
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                level.setBlock(
                        g.offset(dx, 0, dz),
                        Blocks.STONE.defaultBlockState(),
                        3);
                level.setBlock(
                        g.offset(dx, 1, dz),
                        Blocks.AIR.defaultBlockState(),
                        3);
            }
        plant(level, g,
                Blocks.BROWN_MUSHROOM.defaultBlockState());
        var state =
                level.getBlockState(g.above());
        for (int i = 0; i < 3000; i++)
            state.randomTick(level, g.above(),
                    level.random);   //
        // vanilla: 1/25 to spread
        int count = 0;
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++)
                if (level.getBlockState(
                                g.offset(dx,
                                        1, dz))
                        .is(Blocks.BROWN_MUSHROOM))
                    count++;
        h.assertTrue(count == 1,
                "mushroom spread: " + count);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void plantsBreakWithoutDrops(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h);
        for (int i = 0; i < PLANTS.length; i++)
            plant(level, floor(h, 1 + i * 2, 5),
                    PLANTS[i].defaultBlockState());
        for (int i = 0; i < PLANTS.length;
             i++) {
            BlockPos at = floor(h, 1 + i * 2,
                    5).above();
            if (PLANTS[i] == Blocks.TALL_GRASS)
                at =
                        at.above();   //
            // break the UPPER half
            p.gameMode.destroyBlock(
                    at);   // returns false:
            // the event is cancelled and
            // DungeonPots removes it
        }
        h.runAfterDelay(2, () -> {
            for (int i = 0; i < PLANTS.length;
                 i++) {
                BlockPos g =
                        floor(h, 1 + i * 2, 5);
                h.assertTrue(
                        level.getBlockState(
                                        g.above())
                                .isAir() &&
                                level.getBlockState(
                                                g.above(2))
                                        .isAir(),
                        PLANTS[i] +
                                " (or a tall " +
                                "grass half) " +
                                "still there");
            }
            AABB box = new AABB(
                    floor(h, 0, 5)).inflate(12);
            h.assertTrue(
                    level.getEntitiesOfClass(
                            ItemEntity.class,
                            box).isEmpty(),
                    "plants dropped items");
            p.discard();
            h.succeed();
        });
    }
}
