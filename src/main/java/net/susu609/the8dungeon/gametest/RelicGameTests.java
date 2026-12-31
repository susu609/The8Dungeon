package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonSavedData;
import net.susu609.the8dungeon.dungeon.DungeonService;
import net.susu609.the8dungeon.dungeon.DungeonShop;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomCombat;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.dungeon.ShopOffers;
import net.susu609.the8dungeon.dungeon.ShopOffers.Kind;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.relic.AimZone;
import net.susu609.the8dungeon.relic.Dice6;
import net.susu609.the8dungeon.relic.RelicCharge;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.relic.RelicTargets;
import net.susu609.the8dungeon.stat.EntityResources;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.combat.SlowedTime;
import net.susu609.the8dungeon.world.combat.Stun;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The 8 Relics. Run: sh ./gradlew runGameTestServer */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class RelicGameTests {

    private static ServerPlayer player(GameTestHelper h, Item held, Vec3 at) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "relic"));
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(c);
        level.getServer().getPlayerList().placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(at);
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, p, 0, "f_8921_"); // spawnInvulnerableTime
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
        return p;
    }

    /** Stands at x 1.5 and looks along +x. */
    private static ServerPlayer player(GameTestHelper h, Item held) {
        ServerPlayer p = player(h, held, h.absoluteVec(new Vec3(1.5, 0, 1.5)));
        lookAt(p, h.absoluteVec(new Vec3(3.5, 1, 1.5)));
        return p;
    }

    private static void lookAt(ServerPlayer p, Vec3 point) {
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, point);
    }

    private static Zombie zombie(GameTestHelper h, double x, double z) {
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(h.absoluteVec(new Vec3(x, 0, z)));
        zombie.setPersistenceRequired();
        h.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static boolean use(ServerPlayer p) {
        ItemStack held = p.getMainHandItem();
        return held.use(p.level(), p, InteractionHand.MAIN_HAND).getResult() != InteractionResult.FAIL;
    }

    private static int burn(LivingEntity e) {
        return StackingMobEffect.getStacks(e, ModMobEffectsRegistry.BURN.get());
    }

    private static int bleeding(LivingEntity e) {
        return StackingMobEffect.getStacks(e, ModMobEffectsRegistry.BLEEDING.get());
    }

    private static void leave(ServerPlayer p) {
        p.server.getPlayerList().remove(p);
    }

    @GameTest(template = "empty", batch = "relic_wand")
    public static void emberWandBurnsAndCosts(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.EMBER_WAND.get());
        Zombie z = zombie(h, 3.5, 1.5);
        float mana = EntityResources.getMana(p);
        h.assertTrue(use(p), "wand did not fire");
        h.assertTrue(burn(z) == 4, "Burn " + burn(z));
        h.assertTrue(mana - EntityResources.getMana(p) == 6, "mana cost");
        ItemStack wand = p.getMainHandItem();
        h.assertTrue(wand.getDamageValue() == 1, "durability");
        h.assertTrue(p.getCooldowns().isOnCooldown(wand.getItem()), "no white cooldown");
        EntityResources.setMana(p, 5);
        h.assertFalse(use(p), "fired without mana");
        h.assertTrue(wand.getDamageValue() == 1 && burn(z) == 4, "refused use was not free");
        leave(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "relic_hook")
    public static void ironHookPullsLightEnemiesOnly(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.IRON_HOOK.get());
        Zombie z = zombie(h, 6.5, 1.5);
        z.getAttribute(ModAttributesRegistry.CON.get()).setBaseValue(6);
        p.getAttribute(ModAttributesRegistry.STR.get()).setBaseValue(5);
        lookAt(p, z.getBoundingBox().getCenter());
        h.assertFalse(use(p), "pulled an enemy with CON above STR");
        p.getAttribute(ModAttributesRegistry.STR.get()).setBaseValue(6);
        h.assertTrue(use(p), "did not pull");
        h.assertTrue(Stun.isStunned(z), "not stunned");
        h.runAfterDelay(14, () -> {
            float distance = z.distanceTo(p);
            leave(p);
            if (distance < 0.8F || distance > 2.5F) h.fail("zombie ended " + distance + " blocks away");
            h.succeed();
        });
    }

    /**
     * The red box shown while aiming and the
     * refusal on use follow the same rule.
     */
    @GameTest(template = "empty",
            batch = "relic_zone")
    public static void aimZoneAgreesWithUse(
            GameTestHelper h) {
        ServerPlayer p = player(h,
                ModItemsRegistry.IRON_HOOK.get());
        AimZone zone =
                ((RelicItem) p.getMainHandItem()
                        .getItem()).aimZone();
        Zombie z = zombie(h, 6.5, 1.5);
        lookAt(p,
                z.getBoundingBox().getCenter());
        p.getAttribute(
                        ModAttributesRegistry.STR.get())
                .setBaseValue(5);
        z.getAttribute(
                        ModAttributesRegistry.CON.get())
                .setBaseValue(6);
        h.assertTrue(RelicTargets.aim(p,
                                p.getEyePosition(),
                                p.getLookAngle(), zone.range())
                        .enemy() == z,
                "zone misses the enemy");
        h.assertFalse(
                zone.canAffect().test(p, z) ||
                        use(p), "heavy enemy");
        z.getAttribute(
                        ModAttributesRegistry.CON.get())
                .setBaseValue(5);
        h.assertTrue(
                zone.canAffect().test(p, z) &&
                        use(p), "light enemy");
        leave(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "relic_bell")
    public static void rustyBellLastsLongerUpClose(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.RUSTY_BELL.get());
        Zombie near = zombie(h, 2.5, 1.5), far = zombie(h, 6.5, 1.5);
        near.setTarget(p);
        far.setTarget(p);
        float hp = p.getHealth();
        h.assertTrue(use(p), "bell did not ring");
        int nearSlow = near.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration();
        int farSlow = far.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration();
        h.assertTrue(nearSlow > farSlow && farSlow >= 20, "slow " + nearSlow + " / " + farSlow);
        Vec3 at = near.position();
        h.runAfterDelay(14, () -> {
            h.assertTrue(Stun.isStunned(near) && !Stun.isStunned(far), "stun times");
            double moved = near.position().subtract(at).horizontalDistance();
            h.assertTrue(p.getHealth() == hp, "stunned mob attacked");
            if (moved > 0.1) h.fail("stunned mob moved " + moved);
        });
        h.runAfterDelay(60, () -> {
            boolean hurt = p.getHealth() < hp;
            leave(p);
            h.assertTrue(hurt, "mob never woke up from the stun");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "relic_mirror")
    public static void pocketMirrorSendsArrowsBack(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.POCKET_MIRROR.get());
        Zombie shooter = zombie(h, 6.5, 1.5);
        shooter.setNoAi(true);
        float hp = p.getHealth(), mobHp = shooter.getHealth();
        h.assertTrue(use(p), "mirror did not work");
        shoot(shooter, p);
        h.runAfterDelay(15, () -> {
            h.assertTrue(p.getHealth() == hp, "the arrow hurt the player");
            h.assertTrue(shooter.getHealth() < mobHp, "the arrow did not come back");
            shoot(shooter, p);
        });
        h.runAfterDelay(30, () -> {
            boolean hurt = p.getHealth() < hp;
            leave(p);
            h.assertTrue(hurt, "still reflecting after 0.5 s");
            h.succeed();
        });
    }

    private static void shoot(Mob shooter, ServerPlayer p) {
        Arrow arrow = new Arrow(shooter.level(), shooter);
        Vec3 way = p.getEyePosition().subtract(0, 0.4, 0).subtract(arrow.position());
        arrow.shoot(way.x, way.y, way.z, 1.6F, 0F);
        shooter.level().addFreshEntity(arrow);
    }

    @GameTest(template = "empty", batch = "relic_boots", timeoutTicks = 160)
    public static void swiftstepBootsFadeAndBlockSlowness(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.SWIFTSTEP_BOOTS.get());
        double base = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400, 1));
        h.assertTrue(use(p), "boots did not work");
        h.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "old Slowness stayed");
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400, 1));
        h.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "new Slowness landed");
        expectSpeed(h, p, base * 1.4, base * 0.001);
        // A mock player has no client that ticks it.
        for (int t = 1; t <= 121; t++) h.runAfterDelay(t, p::doTick);
        h.runAfterDelay(60, () -> expectSpeed(h, p, base * 1.2, base * 0.03));
        h.runAfterDelay(122, () -> {
            expectSpeed(h, p, base, base * 0.001);
            leave(p);
            h.succeed();
        });
    }

    private static void expectSpeed(GameTestHelper h, ServerPlayer p, double want, double margin) {
        double got = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (Math.abs(got - want) > margin) h.fail("speed " + got + ", expected " + want);
    }

    @GameTest(template = "empty", batch = "relic_slow_time", timeoutTicks = 140)
    public static void slowedTimeRunsAt80Percent(GameTestHelper h) {
        Zombie z = zombie(h, 2.5, 2.5);
        z.setNoAi(true);
        SlowedTime.start(h.getLevel(), z.getBoundingBox().inflate(1), 100);
        int start = z.tickCount;
        StackingMobEffect.addStacks(z, ModMobEffectsRegistry.BURN.get(), 4);
        h.runAfterDelay(50, () -> {
            int ticks = z.tickCount - start;
            if (ticks < 39 || ticks > 41) h.fail("ran " + ticks + " of 50 ticks");
            h.assertTrue(burn(z) == 2, "Burn slowed down: " + burn(z) + " stacks");
            h.assertTrue(z.canUpdate(), "pause leaked out of the level tick");
        });
        h.runAfterDelay(130, () -> {
            int ticks = z.tickCount - start;
            if (ticks < 109 || ticks > 111) h.fail("still slow after the end: " + ticks);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "relic_timer")
    public static void fastHitsDoNotDelayBleeding(GameTestHelper h) {
        Zombie z = zombie(h, 2.5, 2.5);
        z.setNoAi(true);
        float hp = z.getHealth();
        for (int t = 0; t <= 26; t += 13)
            h.runAfterDelay(t, () -> StackingMobEffect.addStacks(z, ModMobEffectsRegistry.BLEEDING.get(), 1));
        h.runAfterDelay(25, () -> {
            h.assertTrue(z.getHealth() < hp, "hits every 13 ticks put Bleeding off");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "relic_charge")
    public static void relicsChargeAnywhereInTheInventory(
            GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.SWIFTSTEP_BOOTS.get());
        ItemStack boots = p.getMainHandItem();
        h.assertTrue(use(p) && RelicCharge.roomsLeft(boots) == 2, "use did not empty the charge");
        h.assertFalse(use(p), "used without charge");
        h.assertTrue(boots.getDamageValue() == 1, "refused use cost durability");
        ItemStack stored = boots.copy();
        p.getInventory().setItem(20, stored);
        RelicCharge.onRoomClear(p);
        h.assertTrue(RelicCharge.roomsLeft(boots) == 1, "no charge after one room");
        RelicCharge.onRoomClear(p);
        h.assertTrue(RelicCharge.roomsLeft(boots) == 0 && use(p), "not ready after two rooms");
        h.assertTrue(
                RelicCharge.roomsLeft(stored) ==
                        0,
                "no charge outside the hotbar");
        boots.setDamageValue(boots.getMaxDamage() - 1);
        RelicCharge.onRoomClear(p);
        RelicCharge.onRoomClear(p);
        use(p);
        h.assertTrue(p.getMainHandItem().isEmpty(), "did not break on the last use");
        leave(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "relic_dice")
    public static void diceRerollsRunesOnPedestals(GameTestHelper h) {
        ServerPlayer p = player(h, ModItemsRegistry.DICE_6.get());
        PedestalEntity pedestal = ModEntitiesRegistry.PEDESTAL.get().create(h.getLevel());
        pedestal.moveTo(h.absoluteVec(new Vec3(3.5, 0, 3.5)));
        h.getLevel().addFreshEntity(pedestal);
        AABB box = pedestal.getBoundingBox().inflate(0.6, 2, 0.6);
        h.assertTrue(Dice6.rerollPedestals(p, box) == 0, "rerolled an empty pedestal");
        pedestal.placeRune(h.getLevel(), "might");
        for (int i = 0; i < 20; i++) {
            String before = pedestal.runeId();
            h.assertTrue(Dice6.rerollPedestals(p, box) == 1, "nothing rerolled");
            h.assertFalse(pedestal.runeId().equals(before), "same Rune again");
        }
        int shown = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.ItemDisplay.class, box).size();
        h.assertTrue(shown == 1, shown + " Rune displays on one pedestal");
        RelicItem dice = (RelicItem) ModItemsRegistry.DICE_6.get();
        for (int i = 0; i < 20; i++) h.assertTrue(Dice6.otherRelic(p, dice) != dice, "same Relic again");
        leave(p);
        h.succeed();
    }

    /** A shop with one Relic on sale, laid out at the test area. */
    @GameTest(template = "empty", batch = "relic_dice_shop")
    public static void diceRerollsRunesAndRelicsInTheShop(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, ModItemsRegistry.DICE_6.get());
        DungeonLayout layout = null;
        DungeonLayout.Room shop = null;
        for (long seed = 0; shop == null; seed++) {
            layout = DungeonService.layout(seed, 1);
            for (DungeonLayout.Room room : layout.rooms())
                if (layout.roleOf(room) == DungeonLayout.Role.SHOP) shop = room;
        }
        DungeonView view = new DungeonView(DungeonSavedData.get(level), layout, h.absolutePos(BlockPos.ZERO)
                .offset(-shop.cx() * 16, 0, -shop.cz() * 16));
        List<Offer> before = new ArrayList<>(ShopOffers.generate(new WorldRandom(1), shop)
                .subList(0, 13));
        before.set(12, new Offer(12, Kind.RELIC, p.getMainHandItem().copy(), "", 9));
        before.get(1).sold = true;
        ShopOffers.Data data = ShopOffers.Data.get(level);
        data.put(DungeonShop.key(shop), before);
        int rerolled = DungeonShop.reroll(p, view, shop);
        List<Offer> after = data.offers(DungeonShop.key(shop));
        h.assertTrue(rerolled == 2, "rerolled " + rerolled + " offers");
        h.assertFalse(after.get(0).runeId.equals(before.get(0).runeId), "same Rune");
        h.assertTrue(after.get(0).price == before.get(0).price, "price changed");
        h.assertTrue(level.getEntity(after.get(0).visuals[2]) != null, "new Rune cannot be bought");
        h.assertTrue(after.get(12).stack.getItem() instanceof RelicItem relic
                && relic != ModItemsRegistry.DICE_6.get(), "Relic did not become another Relic");
        for (int slot = 1; slot < 12; slot++)
            h.assertTrue(after.get(slot) == before.get(slot), "touched slot " + slot);
        for (int slot : new int[]{0, 12})
            for (UUID id : after.get(slot).visuals) level.getEntity(id).discard();
        leave(p);
        h.succeed();
    }

    /** Uses the real room code: the charge comes from RoomCombat.clear. */
    @GameTest(template = "empty", batch = "relic_whetstone")
    public static void whetstoneWorksInTheFightItIsUsedIn(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        DungeonView view = DungeonView.of(level);
        if (view == null) throw new IllegalStateException("Dungeon required");
        var room = view.layout().start();
        RoomState original = view.data().state(room.id());
        Vec3 center = DungeonBuilder.roomCenter(view.origin(), room);
        level.getChunkAt(BlockPos.containing(center));
        ServerPlayer p = player(h, ModItemsRegistry.WORN_WHETSTONE.get(), center);
        Zombie z = EntityType.ZOMBIE.create(level);
        z.moveTo(center.add(1, 0, 0));
        z.setNoAi(true);
        z.addTag(RoomTag.of(room));
        level.addFreshEntity(z);
        ItemStack stone = p.getMainHandItem();
        try {
            h.assertFalse(use(p),
                    "used outside a fight");
            h.assertTrue(RelicCharge.roomsLeft(
                            stone) == 0 &&
                            stone.getDamageValue() == 0,
                    "refused use cost " +
                            "something");
            view.data().setState(room.id(), RoomState.COMBAT);
            h.assertTrue(use(p),
                    "whetstone did not work");
            hit(p, z);
            h.assertTrue(bleeding(z) == 1,
                    "no Bleeding in the fight" +
                            " it was used in");
            RoomCombat.clear(level, view, room);
            h.assertTrue(RelicCharge.roomsLeft(stone) == 2, "cleared room did not charge");
            view.data().setState(room.id(), RoomState.COMBAT);
            hit(p, z);
            h.assertTrue(bleeding(z) == 1,
                    "still enchanted in the " +
                            "fight after");
        } finally {
            z.discard();
            leave(p);
            view.data().setState(room.id(), original);
        }
        h.succeed();
    }

    /** One fully charged melee hit. */
    private static void hit(ServerPlayer p, LivingEntity target) {
        ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, p, 1000, "f_20922_"); // attackStrengthTicker
        EntityResources.setStamina(p, EntityResources.getMaxStamina(p));
        target.setHealth(target.getMaxHealth());
        p.attack(target);
    }
}
