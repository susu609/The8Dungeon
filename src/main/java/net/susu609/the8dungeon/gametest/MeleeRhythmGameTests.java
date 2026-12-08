package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.world.entity.ai.PacedMelee;

/**
 * Room melee rhythm: approach -> windup ->
 * strike -> recovery must actually deal
 * damage. Run: sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class MeleeRhythmGameTests {

    private static void floor(
            GameTestHelper h) {
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                h.setBlock(
                        new BlockPos(x, 0, z),
                        Blocks.STONE);
    }

    private static <T extends Mob> T roomMob(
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

    /**
     * Still, AI-less dummy target.
     */
    private static Pig dummy(GameTestHelper h,
                             BlockPos at) {
        Pig pig = h.spawn(EntityType.PIG, at);
        pig.setNoAi(true);
        pig.setInvulnerable(false);
        return pig;
    }

    private static PacedMelee paced(Mob mob) {
        for (WrappedGoal g :
                mob.goalSelector.getAvailableGoals())
            if (g.getGoal() instanceof PacedMelee p)
                return p;
        return null;
    }

    private static void hitsStillTarget(
            GameTestHelper h, Mob mob) {
        Pig pig =
                dummy(h, new BlockPos(3, 1, 2));
        mob.setTarget(pig);
        float full = pig.getHealth();
        h.succeedWhen(() -> {
            mob.setTarget(pig);
            if (pig.getHealth() >= full)
                h.fail("no damage yet");
        });
    }

    @GameTest(template = "empty",
            timeoutTicks = 120)
    public static void zombieHitsStillTarget(
            GameTestHelper h) {
        floor(h);
        hitsStillTarget(h, roomMob(h,
                EntityType.ZOMBIE,
                RoomMob.ZOMBIE,
                new BlockPos(2, 1, 2)));
    }

    @GameTest(template = "empty",
            timeoutTicks = 120)
    public static void meleeSkeletonHitsStillTarget(
            GameTestHelper h) {
        floor(h);
        hitsStillTarget(h, roomMob(h,
                EntityType.SKELETON,
                RoomMob.SKELETON_MELEE,
                new BlockPos(2, 1, 2)));
    }

    /**
     * Windup survives the navigation stop,
     * stepping out during windup dodges, and
     * recovery runs to the end.
     */
    @GameTest(template = "empty",
            timeoutTicks = 160)
    public static void zombieWindupDodgeAndRecovery(
            GameTestHelper h) {
        floor(h);
        Mob z = roomMob(h, EntityType.ZOMBIE,
                RoomMob.ZOMBIE,
                new BlockPos(2, 1, 2));
        Pig pig =
                dummy(h, new BlockPos(3, 1, 2));
        float full = pig.getHealth();
        int[] state =
                {0}; // 0 wait,1 windup,2 rec
        h.onEachTick(() -> {
            z.setTarget(pig);
            PacedMelee p = paced(z);
            if (p == null)
                h.fail("no melee goal");
            if (state[0] == 0
                    && p.susu609$windupTicks() >
                    0) {
                state[0] = 1;
                // Step out of reach mid-windup.
                BlockPos far = h.absolutePos(
                                new BlockPos(2, 1, 2))
                        .offset(0, 0, 8);
                pig.teleportTo(far.getX() + 0.5,
                        far.getY(),
                        far.getZ() + 0.5);
            }
            if (state[0] == 1) {
                if (pig.getHealth() < full)
                    h.fail("hit after dodging");
                if (p.susu609$recoveryTicks() >
                        0)
                    state[0] = 2;
                else if (p.susu609$windupTicks()
                        == 0)
                    h.fail("windup reset, no " +
                            "swing");
            }
            if (state[0] == 2
                    &&
                    p.susu609$recoveryTicks() ==
                            0
                    && pig.getHealth() >= full)
                h.succeed();
        });
    }

    @GameTest(template = "empty",
            timeoutTicks = 120)
    public static void targetDeathCancelsWindup(
            GameTestHelper h) {
        floor(h);
        Mob z = roomMob(h, EntityType.ZOMBIE,
                RoomMob.ZOMBIE,
                new BlockPos(2, 1, 2));
        Pig pig =
                dummy(h, new BlockPos(3, 1, 2));
        boolean[] killed = {false};
        h.onEachTick(() -> {
            PacedMelee p = paced(z);
            if (!killed[0]) {
                z.setTarget(pig);
                if (p.susu609$windupTicks() >
                        0) {
                    pig.discard();
                    killed[0] = true;
                }
                return;
            }
            if (p.susu609$windupTicks() == 0
                    &&
                    p.susu609$recoveryTicks() ==
                            0)
                h.succeed();
        });
    }
}
