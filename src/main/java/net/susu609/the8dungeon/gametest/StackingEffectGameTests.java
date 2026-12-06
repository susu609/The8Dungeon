package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;

/** Run: sh ./gradlew runGameTestServer */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class StackingEffectGameTests {

    private static void expect(GameTestHelper h, int want, int got, String what) {
        if (want != got) h.fail(what + ": expected " + want + ", got " + got);
    }

    @GameTest(batch = "stacking", template = "empty")
    public static void addEffectStacksAndCaps(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2, 1);
        StackingMobEffect bleed = ModMobEffectsRegistry.BLEEDING.get();
        cow.addEffect(new MobEffectInstance(bleed, 20, 0)); // 1
        cow.addEffect(new MobEffectInstance(bleed, 20, 2)); // +3
        expect(h, 4, StackingMobEffect.getStacks(cow, bleed), "stacks");
        StackingMobEffect.addStacks(cow, bleed, 50);
        expect(h, 10, StackingMobEffect.getStacks(cow, bleed), "cap");
        h.succeed();
    }

    @GameTest(batch = "stacking", template = "empty", timeoutTicks = 100)
    public static void decaysOneStackPerSecondThenRemoves(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2, 1);
        cow.setInvulnerable(true); // keep it alive; damage not under test
        StackingMobEffect bleed = ModMobEffectsRegistry.BLEEDING.get();
        StackingMobEffect.addStacks(cow, bleed, 2);
        h.runAfterDelay(10, () -> expect(h, 2,
                StackingMobEffect.getStacks(cow, bleed), "t=10"));
        h.runAfterDelay(30, () -> expect(h, 1,
                StackingMobEffect.getStacks(cow, bleed), "t=30"));
        h.runAfterDelay(50, () -> {
            if (cow.hasEffect(bleed)) h.fail("effect not removed at 0 stacks");
            h.succeed();
        });
    }

    @GameTest(batch = "stacking", template = "empty")
    public static void decayTickDealsDamagePerStack(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2, 1);
        float hp = cow.getHealth();
        StackingMobEffect.addStacks(cow, ModMobEffectsRegistry.BLEEDING.get(), 4);
        h.runAfterDelay(25, () -> {
            float lost = hp - cow.getHealth();
            if (Math.abs(lost - 2.0F) > 0.01F) h.fail("lost " + lost + ", expected 2");
            h.succeed();
        });
    }

    @GameTest(batch = "stacking", template = "empty")
    public static void vanillaEffectUnchanged(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2, 1);
        cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
        cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
        expect(h, 1, cow.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier(), "vanilla amp");
        h.succeed();
    }

    @GameTest(batch = "stacking", template = "empty")
    public static void burnDeals04PerStackUncapped(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2, 1);
        cow.setRemainingFireTicks(0);
        StackingMobEffect burn = ModMobEffectsRegistry.BURN.get();
        StackingMobEffect.addStacks(cow, burn, 15);
        expect(h, 15, StackingMobEffect.getStacks(cow, burn), "no cap at 10");
        float hp = cow.getHealth();
        StackingMobEffect.setStacks(cow, burn, 5);
        h.runAfterDelay(25, () -> {
            float lost = hp - cow.getHealth();
            if (Math.abs(lost - 2.0F) > 0.01F) h.fail("lost " + lost + ", expected 2");
            h.succeed();
        });
    }
}
