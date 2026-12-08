package net.susu609.the8dungeon.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.GameType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity.PickupResult;

import java.util.Iterator;
import java.util.UUID;

/**
 * Rune pickup: right click, Co-op cooldown.
 * Run: sh ./gradlew runGameTestServer
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class RunePickupGameTests {

    private static ServerPlayer player(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new com.mojang.authlib.GameProfile(
                        UUID.randomUUID(), "rune-test"));
        net.minecraft.network.Connection c =
                new net.minecraft.network.Connection(
                        net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        level.getServer().getPlayerList()
                .placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        p.moveTo(at.getX() + 1.5, at.getY() + 1,
                at.getZ() + 1.5);
        return p;
    }

    private static void leave(GameTestHelper h,
                              ServerPlayer p) {
        h.getLevel().getServer().getPlayerList()
                .remove(p);
    }

    private static String[] twoRunes() {
        Iterator<RuneDefinition> it =
                RuneRegistry.all().iterator();
        return new String[]{it.next().id(),
                it.next().id()};
    }

    private static PedestalEntity pedestal(
            GameTestHelper h, int x, String rune) {
        PedestalEntity ped = ModEntitiesRegistry
                .PEDESTAL.get().create(h.getLevel());
        BlockPos at = h.absolutePos(
                new BlockPos(x, 1, 1));
        ped.moveTo(at.getX() + 0.5, at.getY(),
                at.getZ() + 0.5);
        h.getLevel().addFreshEntity(ped);
        ped.placeRune(h.getLevel(), rune);
        return ped;
    }

    @GameTest(template = "empty")
    public static void soloHasNoCooldown(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] r = twoRunes();
        h.assertTrue(pedestal(h, 0, r[0])
                        .takeRune(p, false) == PickupResult.ADDED,
                "first pickup");
        h.assertTrue(pedestal(h, 2, r[1])
                        .takeRune(p, false) == PickupResult.ADDED,
                "solo second pickup at once");
        h.assertTrue(PlayerRunes.cooldownLeft(p) == 0,
                "solo leaves no cooldown");
        leave(h, p);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void coopCooldownSharedAndExpires(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] r = twoRunes();
        PedestalEntity a = pedestal(h, 0, r[0]);
        PedestalEntity b = pedestal(h, 2, r[1]);
        h.assertTrue(a.takeRune(p, true)
                == PickupResult.ADDED, "first");
        h.assertTrue(a.runeId().isEmpty(),
                "display removed on success");
        h.assertTrue(b.takeRune(p, true)
                == PickupResult.COOLDOWN, "blocked");
        h.assertTrue(b.runeId().equals(r[1]),
                "blocked Rune stays on pedestal");
        int left = PlayerRunes.cooldownLeft(p);
        h.assertTrue(left > 0 && left <=
                PlayerRunes.COOP_COOLDOWN_TICKS,
                "cooldown running: " + left);
        // Other player is not affected.
        ServerPlayer q = player(h);
        h.assertTrue(PlayerRunes.cooldownLeft(q) == 0,
                "cooldown is per player");
        leave(h, q);
        h.runAfterDelay(
                PlayerRunes.COOP_COOLDOWN_TICKS + 1,
                () -> {
                    h.assertTrue(b.takeRune(p, true)
                                    == PickupResult.ADDED,
                            "allowed after 200 ticks");
                    leave(h, p);
                    h.succeed();
                });
    }

    @GameTest(template = "empty")
    public static void duplicateDoesNotStartCooldown(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] r = twoRunes();
        PlayerRunes.add(p, r[0]);
        PedestalEntity a = pedestal(h, 0, r[0]);
        h.assertTrue(a.takeRune(p, true)
                == PickupResult.DUPLICATE, "dup");
        h.assertTrue(a.runeId().equals(r[0]),
                "duplicate stays on pedestal");
        h.assertTrue(PlayerRunes.cooldownLeft(p) == 0,
                "duplicate gives no cooldown");
        PedestalEntity bad =
                pedestal(h, 2, "no_such_rune");
        h.assertTrue(bad.takeRune(p, true)
                == PickupResult.INVALID, "invalid");
        h.assertTrue(PlayerRunes.cooldownLeft(p) == 0,
                "invalid gives no cooldown");
        leave(h, p);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rightClickMainHandOnly(
            GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] r = twoRunes();
        PedestalEntity a = pedestal(h, 0, r[0]);
        Interaction hit = (Interaction) h.getLevel()
                .getEntity(a.hitboxId());
        // Left click does nothing.
        p.attack(hit);
        h.assertTrue(a.runeId().equals(r[0]),
                "left click must not pick up");
        p.interactOn(hit, InteractionHand.OFF_HAND);
        h.assertTrue(a.runeId().equals(r[0]),
                "off hand must not pick up");
        p.interactOn(hit, InteractionHand.MAIN_HAND);
        h.assertTrue(a.runeId().isEmpty() &&
                        PlayerRunes.get(p).contains(r[0]),
                "main hand right click picks up");
        leave(h, p);
        h.succeed();
    }
}
