package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.world.combat.MeleeCover;

import java.util.UUID;

/**
 * Melee must not reach over the 1.5 block room obstacles.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class MeleeCoverGameTests {

    // Layout along z: attacker at 0.5, obstacle block 1..2, target at 2.4.
    private static final Vec3 FRONT = new Vec3(1.5, 2, 0.5);
    private static final Vec3 BEHIND = new Vec3(1.5, 2, 2.4);

    private static void wall(GameTestHelper h, BlockState top) {
        for (int x = 0; x < 3; x++) {
            h.setBlock(new BlockPos(x, 2, 1), Blocks.COBBLESTONE);
            h.setBlock(new BlockPos(x, 3, 1), top);
        }
    }

    private static Zombie zombie(ServerLevel level, Vec3 at) {
        Zombie zombie = new Zombie(EntityType.ZOMBIE, level);
        zombie.setNoAi(true);
        zombie.moveTo(at);
        return zombie;
    }

    private static ServerPlayer join(ServerLevel level, Vec3 at) {
        ServerPlayer p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "cover-test"));
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(c);
        level.getServer().getPlayerList().placeNewPlayer(c, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(at);
        return p;
    }

    private static void aimAtHead(ServerPlayer p, LivingEntity target) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
    }

    @GameTest(template = "empty", batch = "melee_cover")
    public static void lowWallBlocksBothSides(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = join(level, h.absoluteVec(FRONT));
        try {
            Zombie z = zombie(level, h.absoluteVec(BEHIND));
            aimAtHead(p, z);
            h.assertTrue(!MeleeCover.blocks(p, z), "open floor must not block");

            h.setBlock(new BlockPos(1, 2, 1), Blocks.DECORATED_POT);
            h.assertTrue(!MeleeCover.blocks(p, z), "a pot must not block");

            wall(h, Blocks.COBBLESTONE_SLAB.defaultBlockState());
            h.assertTrue(p.hasLineOfSight(z), "fixture: the head must be visible over the wall");
            h.assertTrue(MeleeCover.blocks(p, z), "player must not hit over the wall");
            h.assertTrue(MeleeCover.blocks(z, p), "mob must not hit over the wall");

            p.setPos(p.getX(), p.getY() + 1.2, p.getZ());
            aimAtHead(p, z);
            h.assertTrue(MeleeCover.blocks(p, z), "jumping must not bypass the wall");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "melee_cover")
    public static void onTopAndBesideStayHittable(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = join(level, h.absoluteVec(FRONT));
        try {
            wall(h, Blocks.COBBLESTONE_SLAB.defaultBlockState());
            Zombie top = zombie(level, h.absoluteVec(new Vec3(1.5, 3.5, 1.5)));
            aimAtHead(p, top);
            h.assertTrue(!MeleeCover.blocks(p, top), "target on the wall must be hittable");
            Zombie floor = zombie(level, h.absoluteVec(BEHIND));
            h.assertTrue(!MeleeCover.blocks(top, floor), "attacker on the wall must be able to hit down");

            // Only the left column stands: the target is half hidden, the player aims at its open half.
            for (int x = 1; x < 3; x++)
                for (int y = 2; y < 4; y++) h.setBlock(new BlockPos(x, y, 1), Blocks.AIR);
            Zombie corner = zombie(level, h.absoluteVec(new Vec3(0.9, 2, 2.4)));
            p.lookAt(EntityAnchorArgument.Anchor.EYES, corner.getEyePosition().add(h.absoluteVec(new Vec3(1.1, 0, 0))
                    .subtract(h.absoluteVec(new Vec3(0.9, 0, 0)))));
            h.assertTrue(!MeleeCover.blocks(p, corner), "visible half beside the wall must be hittable");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    // Through Player.attack and AttackEntityEvent, inside a real dungeon room.
    @GameTest(template = "empty", batch = "melee_cover")
    public static void serverRejectsHitOverWall(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        DungeonView view = DungeonView.of(level);
        if (view == null) throw new IllegalStateException("Dungeon required");
        DungeonLayout.Room start = view.layout().rooms().stream()
                .filter(r -> view.layout().roleOf(r) == DungeonLayout.Role.START).findFirst().orElseThrow();
        BlockPos base = BlockPos.containing(DungeonBuilder.roomCenter(view.origin(), start));
        BlockPos low = base.south(), high = low.above();
        BlockState oldLow = level.getBlockState(low), oldHigh = level.getBlockState(high);
        ServerPlayer p = join(level, Vec3.atBottomCenterOf(base));
        try {
            Zombie z = zombie(level, Vec3.atBottomCenterOf(base.south(2)));
            aimAtHead(p, z);
            h.assertTrue(DungeonView.isPlaying(p), "fixture: player must be playing");
            level.setBlock(low, Blocks.COBBLESTONE.defaultBlockState(), 2);
            level.setBlock(high, Blocks.COBBLESTONE_SLAB.defaultBlockState(), 2);
            p.attack(z);
            h.assertTrue(z.getHealth() == z.getMaxHealth(), "hit over the wall must deal no damage");
            level.setBlock(low, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(high, Blocks.AIR.defaultBlockState(), 2);
            p.attack(z);
            h.assertTrue(z.getHealth() < z.getMaxHealth(), "without the wall the same hit must land");
        } finally {
            level.setBlock(low, oldLow, 2);
            level.setBlock(high, oldHigh, 2);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }
}
