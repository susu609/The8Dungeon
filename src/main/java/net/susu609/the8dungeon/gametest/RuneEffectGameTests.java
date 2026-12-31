package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.rune.RuneStacks;
import net.susu609.the8dungeon.rune.RuneStats;
import net.susu609.the8dungeon.stat.EntityResources;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public final class RuneEffectGameTests {
    private static void eq(GameTestHelper h,
                           double expected,
                           double actual,
                           String label) {
        h.assertTrue(Double.isFinite(actual) &&
                        Math.abs(expected - actual) <
                                0.001,
                label + ": expected " +
                        expected + ", got " +
                        actual);
    }

    private static void add(GameTestHelper h,
                            ServerPlayer p,
                            String id) {
        h.assertTrue(PlayerRunes.add(p, id) ==
                        PlayerRunes.AddResult.ADDED,
                "Add " + id);
    }

    private static double value(ServerPlayer p,
                                Attribute a) {
        return Objects.requireNonNull(
                p.getAttribute(a)).getValue();
    }

    private static ServerPlayer player(
            GameTestHelper h) {
        var level = h.getLevel();
        UUID id = UUID.randomUUID();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new GameProfile(id, "rt" +
                        id.toString()
                                .substring(0,
                                        12)));
        Connection c = new Connection(
                PacketFlow.SERVERBOUND);
        new EmbeddedChannel(c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(
                new Vec3(1.5, 2, 2.5)));
        for (var a : List.of(
                ModAttributesRegistry.STR,
                ModAttributesRegistry.DEX,
                ModAttributesRegistry.CON,
                ModAttributesRegistry.INT,
                ModAttributesRegistry.SPD,
                ModAttributesRegistry.CHA,
                ModAttributesRegistry.LCK)) {
            Objects.requireNonNull(
                            p.getAttribute(a.get()))
                    .setBaseValue(5);
        }
        DerivedStatHandler.updateDerivedStats(
                p);
        p.setHealth(p.getMaxHealth());
        return p;
    }

    private static void leave(ServerPlayer p) {
        RuneStacks.resetCombat(p);
        p.serverLevel().getServer()
                .getPlayerList().remove(p);
    }

    private static void stat(GameTestHelper h,
                             String id,
                             Attribute a) {
        ServerPlayer p = player(h);
        try {
            eq(h, 5, value(p, a), "base");
            add(h, p, id);
            eq(h, 7, value(p, a), id);
            for (int i = 0; i < 100; i++)
                RuneStats.refresh(p);
            eq(h, 7, value(p, a), "refresh");
            eq(h, 1, Objects.requireNonNull(
                            p.getAttribute(a))
                    .getModifiers().stream()
                    .filter(m -> m.getId()
                            .equals(RuneStats.modifierId(
                                    id)))
                    .count(), "modifier count");
            switch (id) {
                case "vitality" -> {
                    eq(h, 28, p.getMaxHealth(),
                            "max HP");
                    eq(h, 28,
                            EntityResources.getMaxStamina(
                                    p),
                            "max stamina");
                }
                case "wisdom" -> eq(h, 1.4,
                        value(p,
                                ModAttributesRegistry.MANA_REGEN.get()),
                        "mana regen");
                case "celerity" -> eq(h, 5.6,
                        value(p,
                                ModAttributesRegistry.STAMINA_REGEN.get()),
                        "stamina regen");
                case "soul" -> eq(h, 28,
                        EntityResources.getMaxMana(
                                p), "max mana");
            }
            h.assertTrue(
                    PlayerRunes.remove(p, id),
                    "remove");
            eq(h, 5, value(p, a), "restored");
        } finally {
            leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void registry(
            GameTestHelper h) {
        eq(h, 16, RuneRegistry.all().size(),
                "registry count");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void might(GameTestHelper h) {
        stat(h, "might",
                ModAttributesRegistry.STR.get());
    }

    @GameTest(template = "empty")
    public static void finesse(
            GameTestHelper h) {
        stat(h, "finesse",
                ModAttributesRegistry.DEX.get());
    }

    @GameTest(template = "empty")
    public static void vitality(
            GameTestHelper h) {
        stat(h, "vitality",
                ModAttributesRegistry.CON.get());
    }

    @GameTest(template = "empty")
    public static void wisdom(
            GameTestHelper h) {
        stat(h, "wisdom",
                ModAttributesRegistry.INT.get());
    }

    @GameTest(template = "empty")
    public static void celerity(
            GameTestHelper h) {
        stat(h, "celerity",
                ModAttributesRegistry.SPD.get());
    }

    @GameTest(template = "empty")
    public static void soul(GameTestHelper h) {
        stat(h, "soul",
                ModAttributesRegistry.CHA.get());
    }

    @GameTest(template = "empty")
    public static void fortune(
            GameTestHelper h) {
        stat(h, "fortune",
                ModAttributesRegistry.LCK.get());
    }

    private static void defense(
            GameTestHelper h,
            String[] ids,
            float hp,
            double expected) {

        ServerPlayer p = player(h);

        try {
            for (String id : ids) {
                add(h, p, id);
            }

            ObfuscationReflectionHelper.setPrivateValue(
                    ServerPlayer.class,
                    p,
                    0,
                    "f_8921_"
            );

            p.invulnerableTime = 0;

            // Set and verify initial health.
            p.setHealth(hp);

            eq(h, hp, p.getHealth(),
                    "initial health");

            float before = p.getHealth();

            boolean damaged = p.hurt(
                    p.damageSources().generic(),
                    4F
            );

            h.assertTrue(damaged,
                    "Test player rejected " +
                            "incoming damage");

            eq(h, expected,
                    before - p.getHealth(),
                    "incoming damage");

        } finally {
            leave(p);
        }

        h.succeed();
    }

    @GameTest(template = "empty")
    public static void guard(GameTestHelper h) {
        defense(h, new String[]{"guard"}, 20,
                3.68);
    }

    @GameTest(template = "empty")
    public static void lastStandBelow(
            GameTestHelper h) {
        defense(h, new String[]{"last_stand"},
                5, 2.4);
    }

    @GameTest(template = "empty")
    public static void lastStandBoundary(
            GameTestHelper h) {
        defense(h, new String[]{"last_stand"},
                6, 4);
    }

    @GameTest(template = "empty")
    public static void defenseCombination(
            GameTestHelper h) {
        defense(h, new String[]{"guard",
                "last_stand"}, 5, 2.208);
    }

    private static Cow cow(GameTestHelper h,
                           Vec3 pos) {
        Cow c = EntityType.COW.create(
                h.getLevel());
        if (c == null)
            throw new IllegalStateException(
                    "Cow creation failed");
        c.moveTo(pos);
        c.setNoAi(true);
        Objects.requireNonNull(c.getAttribute(
                        Attributes.MAX_HEALTH))
                .setBaseValue(100);
        c.setHealth(100);
        h.getLevel().addFreshEntity(c);
        return c;
    }

    private static void execution(
            GameTestHelper h, float hp,
            double expected) {
        ServerPlayer p = player(h);
        Cow c = null;
        try {
            add(h, p, "execution");
            c = cow(h,
                    p.position().add(1, 0, 0));
            c.setHealth(hp);
            c.hurt(c.damageSources()
                    .playerAttack(p), 4F);
            eq(h, expected, hp - c.getHealth(),
                    "execution damage");
        } finally {
            if (c != null) c.discard();
            leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void executionBelow(
            GameTestHelper h) {
        execution(h, 24, 4.8);
    }

    @GameTest(template = "empty")
    public static void executionBoundary(
            GameTestHelper h) {
        execution(h, 25, 4);
    }

    private static void regen(GameTestHelper h,
                              boolean mana) {
        ServerPlayer p = player(h);
        String id = mana ? "flow" : "breath";
        Attribute a = mana ?
                ModAttributesRegistry.MANA_REGEN.get() :
                ModAttributesRegistry.STAMINA_REGEN.get();
        double base = mana ? 1 : 4;
        try {
            add(h, p, id);
            eq(h, base * 1.2, value(p, a),
                    "regen attribute");
            for (int i = 0; i < 100; i++)
                RuneStats.refresh(p);
            eq(h, base * 1.2, value(p, a),
                    "refresh");
            if (mana) {
                EntityResources.setMana(p, 10);
                h.assertTrue(
                        EntityResources.consumeMana(
                                p, 1),
                        "consume mana");
            } else {
                EntityResources.setStamina(p,
                        10);
                h.assertTrue(
                        EntityResources.consumeStamina(
                                p, 1),
                        "consume stamina");
            }
            for (int i = 0;
                 i < (mana ? 60 : 20); i++)
                EntityResources.tick(p);
            eq(h, 9, mana ?
                            EntityResources.getMana(p) :
                            EntityResources.getStamina(
                                    p),
                    "delay unchanged");
            for (int i = 0; i < 20; i++)
                EntityResources.tick(p);
            eq(h, 9 + base * 1.2, mana ?
                            EntityResources.getMana(p) :
                            EntityResources.getStamina(
                                    p),
                    "20 ticks regen");
            PlayerRunes.remove(p, id);
            eq(h, base, value(p, a),
                    "remove modifier");
        } finally {
            leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void breath(
            GameTestHelper h) {
        regen(h, false);
    }

    @GameTest(template = "empty")
    public static void flow(GameTestHelper h) {
        regen(h, true);
    }

    @GameTest(template = "empty")
    public static void efficiency(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        try {
            add(h, p, "efficiency");
            EntityResources.setStamina(p, 10);
            h.assertTrue(
                    EntityResources.consumeStamina(
                            p, 2), "consume");
            eq(h, 8.3,
                    EntityResources.getStamina(
                            p), "discount");
            EntityResources.setStamina(p, 1.6F);
            h.assertTrue(
                    !EntityResources.consumeStamina(
                            p, 2),
                    "insufficient stamina");
            eq(h, 1.6,
                    EntityResources.getStamina(
                            p),
                    "no debit on failure");
            PlayerRunes.remove(p, "efficiency");
            EntityResources.setStamina(p, 10);
            EntityResources.consumeStamina(p,
                    2);
            eq(h, 8, EntityResources.getStamina(
                    p), "restored cost");
        } finally {
            leave(p);
        }
        h.succeed();
    }

    private static void swing(ServerPlayer p,
                              Cow c,
                              boolean charged) {
        c.invulnerableTime = 0;
        EntityResources.setStamina(p,
                EntityResources.getMaxStamina(
                        p));
        ObfuscationReflectionHelper.setPrivateValue(
                LivingEntity.class, p,
                charged ? 1000 : 0, "f_20922_");
        p.attack(c);
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void momentum(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("momentum"),
                    q = a.join("momentum");
            Cow c = a.target(a.room);
            h.assertTrue(
                    RuneStacks.isCombatHit(p,
                            c),
                    "fixture combat " +
                            "membership");
            swing(p, c, false);
            eq(h, 0, RuneStacks.getStacks(p,
                    "momentum"), "uncharged");
            c.setInvulnerable(true);
            swing(p, c, true);
            c.setInvulnerable(false);
            eq(h, 0, RuneStacks.getStacks(p,
                    "momentum"), "immune");
            c.invulnerableTime = 0;
            c.hurt(c.damageSources().onFire(),
                    1);
            eq(h, 0, RuneStacks.getStacks(p,
                    "momentum"), "indirect");
            double first = 0;
            for (int i = 0; i < 7; i++) {
                float before = c.getHealth();
                swing(p, c, true);
                double damage =
                        before - c.getHealth();
                if (i == 0) {
                    first = damage;
                    h.assertTrue(first > 0,
                            "first hit landed");
                }
                eq(h, first * (1 +
                                0.05 * Math.min(i, 5)),
                        damage,
                        "damage hit " + i);
                eq(h, Math.min(i + 1, 5),
                        RuneStacks.getStacks(p,
                                "momentum"),
                        "stack hit " + i);
            }
            eq(h, 0, RuneStacks.getStacks(q,
                            "momentum"),
                    "coop independence");
            c.discard();
            RoomCombat.clear(h.getLevel(),
                    a.view, a.room);
            eq(h, 0, RuneStacks.getStacks(p,
                            "momentum"),
                    "room clear reset");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void momentumRoomTransfer(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("momentum");
            Cow c = a.target(a.room);
            swing(p, c, true);
            eq(h, 1, RuneStacks.getStacks(p,
                            "momentum"),
                    "initial stack");
            p.moveTo(DungeonBuilder.roomCenter(
                    a.view.origin(), a.other));
            Cow next = a.target(a.other);
            swing(p, next, true);
            eq(h, 1, RuneStacks.getStacks(p,
                            "momentum"),
                    "new combat must start at" +
                            " zero");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void momentumRemove(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("momentum");
            Cow c = a.target(a.room);
            swing(p, c, true);
            eq(h, 1, RuneStacks.getStacks(p,
                            "momentum"),
                    "initial stack");
            PlayerRunes.remove(p, "momentum");
            add(h, p, "momentum");
            eq(h, 0, RuneStacks.getStacks(p,
                            "momentum"),
                    "remove and reacquire");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void harvest(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("harvest");
            Cow c = a.target(a.room);
            a.target(a.room);
            p.setHealth(8);
            c.setHealth(0.5F);
            swing(p, c, true);
            eq(h, 10, p.getHealth(),
                    "kill healing");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void harvestCountsBurnKills(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("harvest");
            Cow c = a.target(a.room);
            a.target(a.room);
            p.setHealth(8);
            c.setHealth(0.1F);
            StackingMobEffect.addStacks(c,
                    ModMobEffectsRegistry.BURN.get(),
                    1, p);
            c.hurt(c.damageSources().onFire(),
                    1F);
            h.assertFalse(c.isAlive(),
                    "burn did not kill");
            eq(h, 10, p.getHealth(),
                    "burn kill healing");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void harvestRejectsUntagged(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("harvest");
            Cow c = a.target(a.room);
            c.removeTag(RoomTag.of(a.room));
            p.setHealth(8);
            c.setHealth(0.5F);
            swing(p, c, true);
            eq(h, 8, p.getHealth(),
                    "untagged mob must not " +
                            "heal");
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "rune_dungeon")
    public static void renewal(
            GameTestHelper h) {
        try (Arena a = new Arena(h)) {
            ServerPlayer p = a.join("renewal"),
                    q = a.join();
            Cow c = a.target(a.room);
            p.setHealth(8);
            q.setHealth(8);
            c.setHealth(0.5F);
            swing(q, c, true);
            h.assertTrue(a.view.data()
                            .state(a.room.id()) ==
                            RoomState.CLEARED,
                    "actual room clear");
            eq(h, 10, p.getHealth(),
                    "renewal owner");
            eq(h, 8, q.getHealth(),
                    "non-owner");
            RoomCombat.clear(h.getLevel(),
                    a.view, a.room);
            eq(h, 10, p.getHealth(),
                    "no duplicate healing");
        }
        h.succeed();
    }

    // Uses a fixed layout in place of the
    // world's own, so close() must put the
    // saved seed back: other tests read it and
    // expect it to match the blocks.
    private static final class Arena
            implements AutoCloseable {
        final GameTestHelper h;
        final CompoundTag before;
        final DungeonView view;
        final DungeonLayout.Room room, other;
        final List<ServerPlayer> players =
                new ArrayList<>();
        final List<Cow> mobs =
                new ArrayList<>();

        Arena(GameTestHelper h) {
            this.h = h;
            DungeonSavedData data =
                    DungeonSavedData.get(
                            h.getLevel());
            before = data.save(
                    new CompoundTag());
            data.set(6102026L);
            view = DungeonView.of(h.getLevel());
            if (view == null)
                throw new IllegalStateException(
                        "Overworld dungeon " +
                                "required");
            var rooms = view.layout().rooms()
                    .stream().filter(r ->
                            view.layout()
                                    .roleOf(r) ==
                                    DungeonLayout.Role.NORMAL)
                    .toList();
            room = rooms.get(0);
            other = rooms.get(1);
            for (var r : List.of(room, other)) {
                Vec3 pos =
                        DungeonBuilder.roomCenter(
                                view.origin(),
                                r);
                h.getLevel().getChunk(
                        (int) Math.floor(
                                pos.x) >> 4,
                        (int) Math.floor(
                                pos.z) >> 4);
                data.setState(r.id(),
                        RoomState.COMBAT);
                // This is a real room: its own
                // mobs would keep it uncleared.
                h.getLevel().getEntitiesOfClass(
                                Mob.class,
                                DungeonBuilder.roomBox(
                                        view.origin(),
                                        r))
                        .forEach(Mob::discard);
            }
        }

        ServerPlayer join(String... ids) {
            ServerPlayer p = player(h);
            players.add(p);
            p.moveTo(DungeonBuilder.roomCenter(
                    view.origin(), room));
            for (String id : ids) add(h, p, id);
            return p;
        }

        Cow target(DungeonLayout.Room r) {
            Cow c = cow(h,
                    DungeonBuilder.roomCenter(
                                    view.origin(), r)
                            .add(1, 0, 0));
            c.addTag(RoomTag.of(r));
            mobs.add(c);
            return c;
        }

        public void close() {
            for (Cow c : mobs) c.discard();
            for (ServerPlayer p : players)
                leave(p);
            RunEndGameTests.restore(view.data(),
                    before);
        }
    }
}
