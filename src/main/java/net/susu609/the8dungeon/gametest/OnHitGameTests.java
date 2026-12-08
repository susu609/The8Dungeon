package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.world.torch.TorchBurn;

import java.util.UUID;

/**
 * On-hit rules and torch durability. Run: sh
 * ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class OnHitGameTests {

    private static ServerPlayer player(
            GameTestHelper h, ItemStack held) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(),
                        "onhit-test"));
        net.minecraft.network.Connection c =
                new net.minecraft.network.Connection(
                        net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(
                c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(
                new net.minecraft.world.phys.Vec3(
                        1.5, 2, 2.5)));
        p.setItemInHand(
                InteractionHand.MAIN_HAND,
                held);
        return p;
    }

    /**
     * Sets the attack cooldown: full = 100%,
     * otherwise just swung (0%).
     */
    private static void cooldown(ServerPlayer p,
                                 boolean full) {
        ObfuscationReflectionHelper.setPrivateValue(
                LivingEntity.class, p,
                full ? 1000 : 0,
                "f_20922_"); //
        // attackStrengthTicker
    }

    private static Cow cow(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2,
                1);
        cow.setNoAi(true);
        return cow;
    }

    private static int burn(LivingEntity e) {
        return StackingMobEffect.getStacks(e,
                ModMobEffectsRegistry.BURN.get());
    }

    private static void expect(GameTestHelper h,
                               int want,
                               int got,
                               String what) {
        if (want != got)
            h.fail(what + ": expected " + want +
                    ", got " + got);
    }

    @GameTest(template = "empty")
    public static void chargedLitTorchAddsOneBurnAndWear(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH, 3));
        cooldown(p, true);
        p.attack(cow);
        expect(h, 1, burn(cow),
                "burn after charged hit");
        expect(h, 1, TorchBurn.wearOf(
                p.getMainHandItem()), "wear");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spamHitHasNoOnHitButWears(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH));
        cooldown(p, false);
        p.attack(cow);
        expect(h, 0, burn(cow),
                "burn after uncharged hit");
        expect(h, 1, TorchBurn.wearOf(
                p.getMainHandItem()), "wear");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unlitTorchNoBurn(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(
                        ModItemsRegistry.TORCH_OFF.get()));
        cooldown(p, true);
        p.attack(cow);
        expect(h, 0, burn(cow),
                "burn from unlit torch");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void immuneTargetNoOnHitNoWear(
            GameTestHelper h) {
        Cow cow = cow(h);
        cow.setInvulnerable(true);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH));
        cooldown(p, true);
        p.attack(cow);
        expect(h, 0, burn(cow),
                "burn on immune target");
        expect(h, 0, TorchBurn.wearOf(
                p.getMainHandItem()), "wear");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void indirectDamageNoOnHit(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH));
        cooldown(p, true);
        cow.hurt(cow.damageSources().thorns(p),
                1F);       // indirect
        cow.hurt(cow.damageSources().onFire(),
                1F);        // effect-like
        expect(h, 0, burn(cow),
                "burn from indirect damage");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void torchBreaksAtMax(
            GameTestHelper h) {
        ItemStack stack =
                new ItemStack(Items.TORCH);
        TorchBurn.setWear(stack,
                TorchBurn.MAX_DURABILITY - 1);
        if (!TorchBurn.wearOnHit(stack))
            h.fail("did not break");
        expect(h, 0, stack.getCount(), "count");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wornTorchStacksToOne(
            GameTestHelper h) {
        ItemStack fresh =
                new ItemStack(Items.TORCH);
        expect(h, 64, fresh.getMaxStackSize(),
                "unworn max");
        ItemStack worn = fresh.copy();
        TorchBurn.setWear(worn, 1);
        expect(h, 1, worn.getMaxStackSize(),
                "worn max");
        TorchBurn.setWear(worn, 0);
        expect(h, 64, worn.getMaxStackSize(),
                "repaired max");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hitSplitsOneTorchKeepsBurnNbt(
            GameTestHelper h) {
        Cow cow = cow(h);
        ItemStack held =
                new ItemStack(Items.TORCH, 5);
        held.getOrCreateTag().putBoolean(
                TorchBurn.TAG_LIT, true);
        held.getOrCreateTag().putInt(
                TorchBurn.TAG_BURN, 500);
        ServerPlayer p = player(h, held);
        cooldown(p, true);
        p.attack(cow);
        ItemStack hand = p.getMainHandItem();
        expect(h, 1, hand.getCount(),
                "hand count");
        expect(h, 1, TorchBurn.wearOf(hand),
                "hand wear");
        expect(h, 500,
                TorchBurn.burnTicksOf(hand),
                "hand burn");
        int unworn = 0;
        for (ItemStack s :
                p.getInventory().items) {
            if (s == hand || !s.is(Items.TORCH))
                continue;
            if (TorchBurn.wearOf(s) != 0 ||
                    TorchBurn.burnTicksOf(s) !=
                            500)
                h.fail("rest changed: " +
                        s.getTag());
            unworn += s.getCount();
        }
        expect(h, 4, unworn, "rest count");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hitWithFullInventoryDropsRest(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH, 3));
        for (int i = 0;
             i < p.getInventory().items.size();
             i++)
            if (i != p.getInventory().selected)
                p.getInventory().items.set(i,
                        new ItemStack(
                                Items.STONE,
                                64));
        cooldown(p, true);
        p.attack(cow);
        expect(h, 1,
                p.getMainHandItem().getCount(),
                "hand count");
        int dropped = 0;
        for (net.minecraft.world.entity.item.ItemEntity e :
                h.getLevel().getEntitiesOfClass(
                        net.minecraft.world.entity.item.ItemEntity.class,
                        p.getBoundingBox()
                                .inflate(4)))
            if (e.getItem().is(Items.TORCH))
                dropped +=
                        e.getItem().getCount();
        expect(h, 2, dropped,
                "dropped torches");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oversizedWornStackIsSplitSafely(
            GameTestHelper h) {
        ItemStack bad =
                new ItemStack(Items.TORCH, 3);
        TorchBurn.setWear(bad, 2);
        ServerPlayer p = player(h, bad);
        TorchBurn.splitOversized(p);
        int total = 0, slots = 0;
        for (ItemStack s :
                p.getInventory().items) {
            if (!s.is(Items.TORCH)) continue;
            expect(h, 1, s.getCount(),
                    "slot count");
            expect(h, 2, TorchBurn.wearOf(s),
                    "wear");
            total += s.getCount();
            slots++;
        }
        expect(h, 3, total, "total");
        expect(h, 3, slots, "slots");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wornTorchDoesNotMergeOnPickup(
            GameTestHelper h) {
        ItemStack a =
                new ItemStack(Items.TORCH);
        TorchBurn.setWear(a, 3);
        ServerPlayer p = player(h, a);
        ItemStack b = a.copy();
        p.getInventory().add(b);
        if (!b.isEmpty()) h.fail("not added");
        expect(h, 1,
                p.getMainHandItem().getCount(),
                "hand count");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoChargedSwingsAddTwoBurn(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                new ItemStack(Items.TORCH));
        cooldown(p, true);
        p.attack(cow);
        cow.invulnerableTime = 0;
        cooldown(p, true);
        p.attack(cow);
        expect(h, 2, burn(cow),
                "burn after two swings");
        expect(h, 2, TorchBurn.wearOf(
                p.getMainHandItem()), "wear");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void offhandTorchNoBurn(
            GameTestHelper h) {
        Cow cow = cow(h);
        ServerPlayer p = player(h,
                ItemStack.EMPTY);
        p.setItemInHand(
                InteractionHand.OFF_HAND,
                new ItemStack(Items.TORCH));
        cooldown(p, true);
        p.attack(cow);
        expect(h, 0, burn(cow),
                "burn from offhand torch");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyWearIsClamped(
            GameTestHelper h) {
        ItemStack stack =
                new ItemStack(Items.TORCH);
        stack.getOrCreateTag().putInt(
                TorchBurn.TAG_WEAR, 20); // max 32 era
        expect(h, TorchBurn.MAX_DURABILITY - 1,
                TorchBurn.wearOf(stack), "wear");
        if (!TorchBurn.wearOnHit(stack))
            h.fail("legacy torch did not break");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void torchBreaksAfterEightHits(
            GameTestHelper h) {
        ItemStack stack =
                new ItemStack(Items.TORCH);
        for (int i = 1; i < 8; i++)
            if (TorchBurn.wearOnHit(stack))
                h.fail("broke at hit " + i);
        if (!TorchBurn.wearOnHit(stack))
            h.fail("did not break at hit 8");
        h.succeed();
    }
}
