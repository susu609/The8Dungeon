package net.susu609.the8dungeon.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.dungeon.RoomTag;

import java.util.UUID;

/**
 * No hurt immunity between hits (tag
 * minecraft:bypasses_cooldown); block and
 * environment damage keep it because they
 * hurt every tick.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class HurtCooldownGameTests {

    private static Cow cow(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, 1, 2,
                1);
        cow.setNoAi(true);
        return cow;
    }

    private static void expectLost(
            GameTestHelper h, LivingEntity e,
            float want, Runnable hits,
            String what) {
        e.setHealth(e.getMaxHealth());
        e.invulnerableTime = 0;
        hits.run();
        float lost = e.getMaxHealth() -
                e.getHealth();
        if (Math.abs(lost - want) > 0.01F)
            h.fail(what + ": expected " + want +
                    ", lost " + lost);
    }

    @GameTest(template = "empty")
    public static void everyHitInOneTickLands(
            GameTestHelper h) {
        Cow cow = cow(h);
        Zombie zombie = h.spawn(
                EntityType.ZOMBIE, 2, 2, 2);
        zombie.setNoAi(true);
        DamageSource melee = h.getLevel()
                .damageSources()
                .mobAttack(zombie);
        expectLost(h, cow, 4F, () -> {
            cow.hurt(melee, 2F);
            cow.hurt(melee, 2F);
        }, "two mob hits");
        expectLost(h, cow, 4F, () -> {
            cow.hurt(melee, 3F);
            cow.hurt(cow.damageSources()
                    .onFire(), 0.5F);
            cow.hurt(cow.damageSources()
                    .magic(), 0.5F);
        }, "Burn and Bleeding after a hit");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void environmentKeepsCooldown(
            GameTestHelper h) {
        Cow cow = cow(h);
        for (DamageSource s : new DamageSource[]{
                cow.damageSources().lava(),
                cow.damageSources().inFire(),
                cow.damageSources().cactus(),
                cow.damageSources().inWall()})
            expectLost(h, cow, 1F, () -> {
                cow.hurt(s, 1F);
                cow.hurt(s, 1F);
            }, s.getMsgId());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void slimeContactOncePerSecond(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        Slime a = slime(h, p), b = slime(h, p);
        float hit = 0F;
        p.setHealth(p.getMaxHealth());
        a.playerTouch(p);
        hit = p.getMaxHealth() - p.getHealth();
        h.assertTrue(hit > 0F,
                "Slime contact dealt nothing");
        a.playerTouch(p);
        h.assertTrue(p.getMaxHealth() -
                        p.getHealth() == hit,
                "One slime hit twice at once");
        b.playerTouch(p);
        h.assertTrue(p.getMaxHealth() -
                        p.getHealth() > hit,
                "Second slime was blocked");
        h.succeed();
    }

    /**
     * Size 1 hurts a little in rooms, and
     * still never outside them.
     */
    @GameTest(template = "empty")
    public static void tinyRoomSlimeHitsLightly(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        Slime wild = slime(h, p), room =
                slime(h, p);
        wild.setSize(1, true);
        room.addTag(RoomTag.of(0));
        RoomMob.sizeSlime(room, 1);
        wild.moveTo(p.position());
        // Side by side, as far apart as
        // entities push each other.
        room.moveTo(
                p.position().add(0.85, 0, 0));
        expectLost(h, p, 0F,
                () -> wild.playerTouch(p),
                "vanilla tiny slime");
        expectLost(h, p, 0.5F, () -> {
                    room.playerTouch(p);
                    room.playerTouch(p);
                },
                "tiny room slime, one hit per" +
                        " second");
        h.succeed();
    }

    private static Slime slime(GameTestHelper h,
                               ServerPlayer p) {
        Slime s = h.spawn(EntityType.SLIME, 1, 2,
                1);
        s.setSize(2, true);
        s.moveTo(p.position());
        return s;
    }

    private static ServerPlayer player(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(),
                        "hurt-test"));
        net.minecraft.network.Connection c =
                new net.minecraft.network.Connection(
                        net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(
                c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(1.5, 2,
                1.5)));
        ObfuscationReflectionHelper.setPrivateValue(
                ServerPlayer.class, p, 0,
                "f_8921_"); // spawnInvulnerableTime
        return p;
    }
}
