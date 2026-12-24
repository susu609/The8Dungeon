package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonArcherGoal;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.dungeon.RoomCombat;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.stat.MonsterStats;
import net.susu609.the8dungeon.world.combat.CombatDamage;

import java.util.List;
import java.util.UUID;

/**
 * Slime / Creeper / Spider room mobs.
 * Run: sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class DungeonMobGameTests {

    private static <T extends Mob> T room(
            GameTestHelper h,
            EntityType<T> type,
            RoomMob variant, BlockPos at) {
        T mob = type.create(h.getLevel());
        variant.equip(mob);
        BlockPos p = h.absolutePos(at);
        mob.moveTo(p.getX() + 0.5, p.getY(),
                p.getZ() + 0.5, 0F, 0F);
        mob.addTag(RoomTag.of(0));
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static double stat(Mob m,
                               net.minecraft.world.entity.ai.attributes.Attribute a) {
        return m.getAttributeBaseValue(a);
    }

    private static void expectSlime(
            GameTestHelper h, Slime s,
            int size) {
        MonsterStats want =
                MonsterStats.slime(size);
        if (s.getSize() != size)
            h.fail("size " + s.getSize());
        if (stat(s,
                ModAttributesRegistry.CON.get()) !=
                want.con
                || stat(s,
                ModAttributesRegistry.STR.get()) !=
                want.str
                || stat(s,
                ModAttributesRegistry.SPD.get()) !=
                want.spd
                || stat(s,
                ModAttributesRegistry.LCK.get()) !=
                want.lck)
            h.fail("size " + size +
                    " stats wrong");
        float max = (float) Math.max(1,
                want.con * 4);
        if (s.getMaxHealth() != max ||
                s.getHealth() != max)
            h.fail("size " + size + " health " +
                    s.getHealth() + "/" +
                    s.getMaxHealth() +
                    ", want " + max);
    }

    @GameTest(template = "empty")
    public static void roomSlimeStatsBySize(
            GameTestHelper h) {
        Slime s = room(h, EntityType.SLIME,
                RoomMob.SLIME,
                new BlockPos(1, 1, 1));
        expectSlime(h, s, 4);
        RoomMob.sizeSlime(s, 2);
        expectSlime(h, s, 2);
        RoomMob.sizeSlime(s, 1);
        expectSlime(h, s, 1);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void vanillaSetSizeKeepsDerivedHealth(
            GameTestHelper h) {
        Slime s = room(h, EntityType.SLIME,
                RoomMob.SLIME,
                new BlockPos(1, 1, 1));
        s.setSize(4, false);   // as on load
        if (s.getMaxHealth() != 24F)
            h.fail("max health " +
                    s.getMaxHealth());
        h.succeed();
    }

    @GameTest(template = "empty",
            timeoutTicks = 60)
    public static void splitChildrenGetFreshStatsAndRoom(
            GameTestHelper h) {
        Slime s = room(h, EntityType.SLIME,
                RoomMob.SLIME,
                new BlockPos(2, 1, 2));
        RoomMob.sizeSlime(s, 2);
        // Bonus the child must not inherit.
        s.getAttribute(
                        ModAttributesRegistry.CON.get())
                .addPermanentModifier(
                        new AttributeModifier(
                                UUID.randomUUID(),
                                "test elite",
                                10,
                                AttributeModifier.Operation.ADDITION));
        s.kill();
        h.assertTrue(RoomCombat.blocksClear(s), "dying parent must block room clear");
        h.succeedWhen(() -> {
            AABB box = new AABB(h.absolutePos(
                    BlockPos.ZERO)).inflate(8);
            List<Slime> kids = h.getLevel()
                    .getEntitiesOfClass(
                            Slime.class,
                            box,
                            Slime::isAlive);
            if (kids.size() < 2)
                h.fail("no split yet");
            h.assertTrue(!RoomCombat.blocksClear(s), "removed parent must not block clear");
            for (Slime k : kids) {
                h.assertTrue(RoomCombat.blocksClear(k), "living child must block clear");
                if (!k.getTags().contains(
                        RoomTag.of(0)))
                    h.fail("child lost room " +
                            "tag");
                expectSlime(h, k, 1);
                if (!k.getAttribute(
                                ModAttributesRegistry.CON.get())
                        .getModifiers()
                        .isEmpty())
                    h.fail("child kept " +
                            "modifier");
            }
        });
    }

    @GameTest(template = "empty")
    public static void slimeContactDamageUsesStrOnce(
            GameTestHelper h) {
        Slime s = room(h, EntityType.SLIME,
                RoomMob.SLIME,
                new BlockPos(1, 1, 1));
        RoomMob.sizeSlime(s, 2);
        // base ATTACK_DAMAGE = size 2, STR 3:
        // 2 + (3 - 5) * 0.25 = 1.5
        double dmg = s.getAttributeValue(
                Attributes.ATTACK_DAMAGE);
        if (dmg != 2.0D) h.fail("base " + dmg);
        double hit =
                CombatDamage.calculateMelee(
                        s, dmg);
        if (hit != 1.5D) h.fail("hit " + hit);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smallSpiderIsHalfSize(
            GameTestHelper h) {
        Spider big = room(h, EntityType.SPIDER,
                RoomMob.SPIDER,
                new BlockPos(1, 1, 1));
        Spider small = room(h,
                ModEntitiesRegistry.SMALL_SPIDER.get(),
                RoomMob.SPIDER_SMALL,
                new BlockPos(3, 1, 3));
        if (Math.abs(small.getBbWidth() * 2 -
                big.getBbWidth()) > 1e-4 ||
                Math.abs(small.getBbHeight() *
                        2 -
                        big.getBbHeight()) >
                        1e-4)
            h.fail("hitbox not 50%");
        if (stat(small,
                ModAttributesRegistry.CON.get()) !=
                2
                || stat(small,
                ModAttributesRegistry.SPD.get()) !=
                7
                || stat(big,
                ModAttributesRegistry.CON.get()) !=
                4
                || stat(big,
                ModAttributesRegistry.SPD.get()) !=
                6)
            h.fail("spider stats wrong");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void vanillaSpiderKeepsTypeStats(
            GameTestHelper h) {
        Spider s = EntityType.SPIDER.create(
                h.getLevel());
        if (stat(s,
                ModAttributesRegistry.SPD.get())
                != MonsterStats.SPIDER.spd)
            h.fail("vanilla spider changed");
        h.succeed();
    }

    @GameTest(template = "empty",
            timeoutTicks = 40)
    public static void roomCreeperKeepsWallsBreaksPot(
            GameTestHelper h) {
        BlockPos wall = new BlockPos(2, 1, 3);
        BlockPos pot = new BlockPos(3, 1, 2);
        h.setBlock(wall, Blocks.COBBLESTONE);
        h.setBlock(pot, Blocks.DECORATED_POT);
        Creeper c = room(h, EntityType.CREEPER,
                RoomMob.CREEPER,
                new BlockPos(2, 1, 2));
        BlockPos p = c.blockPosition();
        h.getLevel().explode(c, p.getX() + 0.5,
                p.getY(), p.getZ() + 0.5, 3F,
                Level.ExplosionInteraction.MOB);
        h.assertBlockPresent(Blocks.COBBLESTONE,
                wall);
        h.assertBlockNotPresent(
                Blocks.DECORATED_POT, pot);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void archerHasLimitedSavedArrows(
            GameTestHelper h) {
        for (int i = 0; i < 30; i++) {
            Mob m = EntityType.SKELETON.create(
                    h.getLevel());
            RoomMob.SKELETON_ARCHER.equip(m);
            int n = DungeonArcherGoal.arrows(m);
            if (n < DungeonArcherGoal.MIN_ARROWS
                    || n > DungeonArcherGoal
                    .MAX_ARROWS)
                h.fail("arrows " + n);
            m.getOffhandItem().shrink(3);
            Mob copy = EntityType.SKELETON
                    .create(h.getLevel());
            copy.load(m.saveWithoutId(
                    new CompoundTag()));
            if (DungeonArcherGoal.arrows(copy)
                    != n - 3
                    || !DungeonArcherGoal
                    .isArcher(copy))
                h.fail("not saved");
        }
        Mob melee = EntityType.SKELETON.create(
                h.getLevel());
        RoomMob.SKELETON_MELEE.equip(melee);
        Mob vanilla = EntityType.SKELETON
                .create(h.getLevel());
        if (DungeonArcherGoal.isArcher(melee)
                || DungeonArcherGoal
                .isArcher(vanilla)
                || DungeonArcherGoal
                .arrows(melee) != 0)
            h.fail("non-archer marked");
        h.succeed();
    }
}
