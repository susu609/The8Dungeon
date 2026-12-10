package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;

/**
 * Prop push + gate open-only GameTests. Run:
 * sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class PropPushGameTests {

    private static <T extends Entity> T spawn(
            GameTestHelper h,
            EntityType<T> type, double x,
            double z) {
        T e = type.create(h.getLevel());
        Vec3 p = h.absoluteVec(
                new Vec3(x, 2, z));
        e.moveTo(p.x, p.y, p.z, 0F, 0F);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    /**
     * Zombie (no AI) touching the prop's
     * west face.
     */
    private static void presser(
            GameTestHelper h, Entity prop) {
        Mob z = spawn(h, EntityType.ZOMBIE, 0,
                0);
        z.setNoAi(true);
        z.setNoGravity(true);
        double halfProp = prop.getBbWidth() / 2,
                halfZ = z.getBbWidth() / 2;
        z.moveTo(
                prop.getX() - halfProp - halfZ -
                        0.01, prop.getY(),
                prop.getZ());
    }

    private static void assertStays(
            GameTestHelper h, Entity e) {
        Vec3 start = e.position();
        presser(h, e);
        h.runAfterDelay(20, () -> {
            h.assertTrue(e.position()
                            .distanceTo(start) < 1.0E-6,
                    "fixed prop moved: " +
                            e.position());
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void plainPropIsPushed(
            GameTestHelper h) {
        Entity chest = spawn(h,
                ModEntitiesRegistry.CHEST.get(),
                2.5, 2.5);
        double x0 = chest.getX();
        presser(h, chest);
        h.runAfterDelay(10, () -> {
            h.assertTrue(
                    chest.getX() - x0 > 0.01,
                    "chest not pushed: dx=" +
                            (chest.getX() -
                                    x0));
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void gateIsNotPushed(
            GameTestHelper h) {
        assertStays(h, spawn(h,
                ModEntitiesRegistry.GATE.get(),
                2.5, 2.5));
    }

    @GameTest(template = "empty")
    public static void pedestalIsNotPushed(
            GameTestHelper h) {
        assertStays(h, spawn(h,
                ModEntitiesRegistry.PEDESTAL.get(),
                2.5, 2.5));
    }

    @GameTest(template = "empty")
    public static void playerCanOnlyOpenGate(
            GameTestHelper h) {
        GateEntity g = spawn(h,
                ModEntitiesRegistry.GATE.get(),
                2.5, 2.5);
        // FakePlayer: not in the player
        // list, so other tests' mobs never
        // target it.
        ServerPlayer p =
                FakePlayerFactory.getMinecraft(
                        h.getLevel());
        {
            g.setLocked(
                    true);                              // combat start
            g.interact(p,
                    InteractionHand.MAIN_HAND);
            h.assertFalse(g.isOpen(),
                    "locked gate opened by " +
                            "player");
            g.setLocked(
                    false);                             // room cleared
            g.interact(p,
                    InteractionHand.MAIN_HAND);
            h.assertTrue(g.isOpen(),
                    "unlocked gate did not " +
                            "open");
            g.interact(p,
                    InteractionHand.MAIN_HAND);
            h.assertTrue(g.isOpen(),
                    "player closed an open " +
                            "gate");
            g.setLocked(
                    true);                              // dungeon can still close
            h.assertFalse(g.isOpen(),
                    "dungeon could not close " +
                            "gate");
            g.setLocked(false);
            g.setOpen(true);
            // save / reload keeps state
            CompoundTag tag = g.saveWithoutId(
                    new CompoundTag());
            GateEntity copy =
                    ModEntitiesRegistry.GATE.get()
                            .create(h.getLevel());
            copy.load(tag);
            h.assertTrue(copy.isOpen() &&
                            !copy.isLocked(),
                    "state lost after reload");
            h.succeed();
        }
    }
}
