package net.susu609.the8dungeon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.relic.Dice6;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.entity.GraveKnight;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.*;

/**
 * From the death of the boss to the victory:
 * silence, pedestals, one Relic each, stairs.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class BossRewardGameTests {

    private static Scene scene(GameTestHelper h,
                               int players) {
        ServerLevel level =
                h.getLevel().getServer()
                        .overworld();
        DungeonView view =
                DungeonView.of(level);
        if (view == null)
            throw new IllegalStateException(
                    "Dungeon required");
        DungeonLayout.Room room =
                view.layout().rooms().stream()
                        .filter(r ->
                                view.layout()
                                        .roleOf(r) ==
                                        DungeonLayout.Role.BOSS)
                        .findFirst()
                        .orElseThrow();
        Map<ServerPlayer, GameType> others =
                new HashMap<>();
        for (ServerPlayer p : List.copyOf(
                level.getServer()
                        .getPlayerList()
                        .getPlayers())) {
            others.put(p,
                    p.gameMode.getGameModeForPlayer());
            p.setGameMode(GameType.SPECTATOR);
        }
        Scene scene =
                new Scene(level, view, room,
                        new ArrayList<>(),
                        others, view.data()
                        .save(new CompoundTag()));
        level.setChunkForced(
                scene.chunk().getX() >> 4,
                scene.chunk().getZ() >> 4,
                true);
        for (int i = 0; i < players; i++)
            scene.party().add(join(level,
                    view.origin(), room));
        return scene;
    }

    private static ServerPlayer join(
            ServerLevel level, BlockPos origin,
            DungeonLayout.Room room) {
        UUID id = UUID.randomUUID();
        ServerPlayer p = new ServerPlayer(
                level.getServer(), level,
                new GameProfile(id, "br" +
                        id.toString()
                                .substring(0,
                                        8)));
        Connection connection = new Connection(
                PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList()
                .placeNewPlayer(connection, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(DungeonBuilder.roomCenter(
                origin, room));
        return p;
    }

    private static void clearBossRoom(Scene s) {
        s.view().data().setState(s.room().id(),
                RoomState.COMBAT);
        RoomCombat.clear(s.level(), s.view(),
                s.room());
    }

    @GameTest(template = "empty",
            batch = "boss_solo",
            timeoutTicks = 200)
    public static void soloFromBossToVictory(
            GameTestHelper h) {
        Scene s = scene(h, 1);
        h.runAfterDelay(40,
                () -> {   // the forced chunk
            // needs time to tick entities
                    try {
                        ServerPlayer p =
                                s.party()
                                        .get(0);
                        p.getInventory()
                                .add(new ItemStack(
                                        ModItemsRegistry.DICE_6.get()));
                        clearBossRoom(s);
                        s.data().begin(s.room()
                                        .id()
                                , 1,
                                s.data()
                                        .relics());   // drop ticks already counted
                        s.tick(BossReward.SILENCE -
                                1);
                        h.assertTrue(s.offered()
                                        .isEmpty(),
                                "the silence " +
                                        "must" +
                                        " be " +
                                        "empty");
                        s.tick(1);
                        h.assertTrue(s.offered()
                                        .size() == 1,
                                "first pedestal alone, got " +
                                        s.offered()
                                                .size());
                        s.tick(2 *
                                BossReward.GAP);
                        Set<Item> items =
                                new HashSet<>();
                        s.offered().forEach(
                                ped -> items.add(
                                        ped.relic()
                                                .getItem()));
                        h.assertTrue(
                                items.size() ==
                                        3 &&
                                        !items.contains(
                                                ModItemsRegistry.DICE_6.get()),
                                "three different Relics, none owned: " +
                                        items);

                        h.assertTrue(
                                Dice6.rerollPedestals(
                                        p,
                                        DungeonBuilder.roomBox(
                                                s.view()
                                                        .origin(),
                                                s.room())) ==
                                        3,
                                "the dice must reroll the Relics");
                        h.assertTrue(s.offered()
                                        .stream()
                                        .noneMatch(
                                                ped -> items.contains(
                                                        ped.relic()
                                                                .getItem())),
                                "rerolled into an old Relic");

                        PedestalEntity chosen =
                                s.offered()
                                        .get(0);
                        Item relic =
                                chosen.relic()
                                        .getItem();
                        h.assertTrue(
                                BossReward.take(
                                        p,
                                        chosen) &&
                                        BossReward.owns(
                                                p,
                                                relic),
                                "Relic not given");
                        h.assertTrue(s.offered()
                                        .isEmpty(),
                                "the other two must vanish");

                        Vec3 bottom =
                                BossExit.area(
                                                s.view(),
                                                s.room())
                                        .getCenter();
                        s.tick(BossReward.EXIT_DELAY);
                        h.assertTrue(s.data()
                                        .exitOpen(),
                                "exit closed");
                        h.assertTrue(
                                !s.view().data()
                                        .runOver(),
                                "the run must" +
                                        " go " +
                                        "on until the player leaves");
                        walkStairs(h, s, p);
                        h.assertTrue(
                                !s.view().data()
                                        .won() &&
                                        p.getY() >
                                                -1,
                                "must not win" +
                                        " from the top, " +
                                        bottom);
                    } catch (
                            RuntimeException e) {
                        s.close();
                        throw e;
                    }
                });
        // BossExit checks every 5 ticks of
        // real game time.
        h.runAfterDelay(41, () -> {
            try {
                ServerPlayer p =
                        s.party().get(0);
                AABB area =
                        BossExit.area(s.view(),
                                s.room());
                p.moveTo(area.getCenter().x,
                        area.minY + 1,
                        area.getCenter().z);
                h.assertTrue(BossExit.hasLeft(p,
                                s.view(),
                                s.room()),
                        "below the floor " +
                                "counts as " +
                                "left");
            } catch (RuntimeException e) {
                s.close();
                throw e;
            }
        });
        for (int delay = 42; delay < 48;
             delay++)
            h.runAfterDelay(delay, () -> {
                ServerPlayer p =
                        s.party().get(0);
                AABB area =
                        BossExit.area(s.view(),
                                s.room());
                p.moveTo(area.getCenter().x,
                        area.minY + 1,
                        area.getCenter().z);
            });
        h.runAfterDelay(49, () -> {
            boolean won =
                    s.view().data().won() &&
                            s.view().data()
                                    .runOver();
            boolean saved =
                    DungeonSavedData.load(
                                    s.view().data()
                                            .save(new CompoundTag()))
                            .won();
            s.close();
            h.assertTrue(won && saved,
                    "walking down must win " +
                            "the run");
            h.succeed();
        });
    }

    /**
     * The stairs are really there: each step
     * is half a block to one block lower
     * than the last.
     */
    private static void walkStairs(
            GameTestHelper h, Scene s,
            ServerPlayer p) {
        AABB area = BossExit.area(s.view(),
                s.room());
        int surface =
                s.view().origin().getY() + 1,
                stairs = 0;
        for (BlockPos pos :
                BlockPos.betweenClosed(
                BlockPos.containing(area.minX,
                        area.minY, area.minZ),
                BlockPos.containing(
                        area.maxX - 0.1,
                        surface - 1,
                        area.maxZ - 0.1))) {
            if (!(s.level().getBlockState(pos)
                    .getBlock() instanceof net.minecraft.world.level.block.StairBlock))
                continue;
            stairs++;
            for (BlockPos up = pos.above();
                 up.getY() <= pos.getY() + 3;
                 up = up.above())
                h.assertTrue(s.level()
                                .getBlockState(up)
                                .isAir(),
                        "no headroom at " + up);
        }
        h.assertTrue(stairs == 12,
                "12 stairs expected, got " +
                        stairs);
        // The opening: as big as a door, in a
        // wall that leads to no other room.
        var in = BossExit.facing(s.view(),
                s.room());
        Vec3 top = area.getCenter().relative(in,
                3.5);
        DungeonLayout.Room behind =
                s.view().roomAtChunk(
                        net.minecraft.util.Mth.floor(
                                area.getCenter().x) >>
                                4,
                        net.minecraft.util.Mth.floor(
                                area.getCenter().z) >>
                                4);
        h.assertTrue(behind == null,
                "stairs inside another room");
        Vec3 half = Vec3.atLowerCornerOf(
                        in.getClockWise().getNormal())
                .scale(0.5);
        for (int up = 0; up < 4; up++)
            for (Vec3 side : List.of(half,
                    half.reverse())) {
                BlockPos pos =
                        BlockPos.containing(
                                top.x + side.x,
                                surface + up,
                                top.z + side.z);
                h.assertTrue(s.level()
                                .getBlockState(pos)
                                .isAir() == up < 3,
                        "opening 2x3, at " +
                                pos +
                                " up " + up);
            }
        p.moveTo(DungeonBuilder.roomCenter(
                s.view().origin(), s.room()));
    }

    @GameTest(template = "empty",
            batch = "boss_coop",
            timeoutTicks = 200)
    public static void everyPlayerTakesOne(
            GameTestHelper h) {
        Scene s = scene(h, 2);
        h.runAfterDelay(40, () -> {
            try {
                clearBossRoom(s);
                s.tick(BossReward.SILENCE +
                        3 * BossReward.GAP + 1);
                List<PedestalEntity> offered =
                        s.offered();
                h.assertTrue(
                        offered.size() == 4,
                        "two players need 4 " +
                                "pedestals, " +
                                "got " +
                                offered.size());
                BossRewardData loaded =
                        BossRewardData.load(
                                s.data()
                                        .save(new CompoundTag()));
                h.assertTrue(
                        loaded.shown() == 4 &&
                                loaded.relics()
                                        .equals(s.data()
                                                .relics()),
                        "lost after reload");
                Item secondRelic =
                        offered.get(1).relic()
                                .getItem();
                h.assertTrue(BossReward.take(
                                s.party().get(0),
                                offered.get(0)),
                        "first player");
                h.assertTrue(!BossReward.take(
                                s.party().get(0),
                                offered.get(1)),
                        "nobody takes two");
                h.assertTrue(
                        s.offered().size() == 3,
                        "the rest must wait " +
                                "for the " +
                                "second " +
                                "player");
                // On the pedestal itself,
                // not on
                // the Relic above it.
                offered.get(1).interact(
                        s.party().get(1),
                        InteractionHand.MAIN_HAND);
                h.assertTrue(BossReward.owns(
                                s.party().get(1),
                                secondRelic) &&
                                s.offered().isEmpty(),
                        "all chosen: the rest" +
                                " must vanish");
                s.party().get(0)
                        .moveTo(0, -3, 0);
            } finally {
                s.close();
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty",
            batch = "boss_coop")
    public static void relicPoolFallsBackToOwned(
            GameTestHelper h) {
        Scene s = scene(h, 1);
        try {
            List<RelicItem> all =
                    RelicItem.all();
            for (RelicItem relic : all.subList(
                    0, all.size() - 1))
                s.party().get(0).getInventory()
                        .add(new ItemStack(
                                relic));
            List<String> relics =
                    BossReward.pickRelics(
                            new WorldRandom(7L),
                            s.party(), 3);
            h.assertTrue(new HashSet<>(
                            relics).size() == 3,
                    "always three different " +
                            "Relics: " +
                            relics);
            h.assertTrue(relics.get(0)
                            .equals("susu609:" +
                                    net.minecraftforge.registries.ForgeRegistries.ITEMS
                                            .getKey(all.get(
                                                    all.size() -
                                                            1))
                                            .getPath()),
                    "the new Relic comes " +
                            "first");
        } finally {
            s.close();
        }
        h.succeed();
    }

    /**
     * A hit during the windup shows a
     * warning and still leaves time to
     * dodge; the aim follows until the lock.
     */
    @GameTest(template = "empty",
            batch = "boss_dash",
            timeoutTicks = 300)
    public static void counterDashWarnsAndAimsUntilLock(
            GameTestHelper h) {
        ServerLevel level = h.getLevel();
        GraveKnight knight =
                ModEntitiesRegistry.GRAVE_KNIGHT.get()
                        .create(level);
        var target =
                EntityType.PIG.create(level);
        if (knight == null || target == null)
            throw new IllegalStateException(
                    "no entity");
        target.setNoAi(true);
        knight.moveTo(h.absoluteVec(
                new Vec3(1.5, 0, 1.5)));
        target.moveTo(h.absoluteVec(
                new Vec3(1.5, 0, 4.5)));
        level.addFreshEntity(knight);
        level.addFreshEntity(target);
        knight.setTarget(target);
        int[] hitAt = {-1}, released = {-1};
        h.onEachTick(() -> {
            knight.setTarget(target);
            int now = (int) h.getTick();
            if (hitAt[0] < 0 &&
                    knight.isCharging()) {
                knight.onPlayerAttack();
                if (!knight.isCountering())
                    return;   // first tick
                // of the windup
                hitAt[0] = now;
                target.moveTo(h.absoluteVec(
                        new Vec3(4.5, 0, 1.5)));
            } else if (hitAt[0] >= 0 &&
                    released[0] < 0 &&
                    !knight.isCharging())
                released[0] = now;
        });
        h.succeedWhen(() -> {
            h.assertTrue(released[0] >= 0,
                    "no dash yet");
            int warning =
                    released[0] - hitAt[0];
            h.assertTrue(warning >= 10 &&
                            warning <= 15,
                    "warning lasted " +
                            warning + " ticks");
            h.assertTrue(!knight.isCountering(),
                    "the warning must end " +
                            "with the dash");
            Vec3 look =
                    Vec3.directionFromRotation(
                            0,
                            knight.getYRot());
            Vec3 want = h.absoluteVec(
                            new Vec3(4.5, 0,
                                    1.5))
                    .subtract(h.absoluteVec(
                            new Vec3(1.5, 0,
                                    1.5)))
                    .normalize();
            h.assertTrue(look.dot(want) > 0.95,
                    "aim did not follow the " +
                            "target");
            knight.discard();
            target.discard();
        });
    }

    private record Scene(ServerLevel level,
                         DungeonView view,
                         DungeonLayout.Room room,
                         List<ServerPlayer> party,
                         Map<ServerPlayer,
                                 GameType> others,
                         CompoundTag before) {
        BossRewardData data() {
            return BossRewardData.get(level);
        }

        List<PedestalEntity> offered() {
            AABB box = DungeonBuilder.roomBox(
                    view.origin(), room);
            return level.getEntitiesOfClass(
                    PedestalEntity.class, box,
                    p -> !p.relic().isEmpty());
        }

        /**
         * The scene without waiting for real
         * ticks.
         */
        void tick(int ticks) {
            for (int i = 0; i < ticks; i++)
                BossReward.onLevelTick(
                        new TickEvent.LevelTickEvent(
                                net.minecraftforge.fml.LogicalSide.SERVER,
                                TickEvent.Phase.END,
                                level,
                                () -> true));
        }

        void close() {
            party.forEach(level.getServer()
                    .getPlayerList()::remove);
            others.forEach(
                    ServerPlayer::setGameMode);
            AABB box = DungeonBuilder.roomBox(
                            view.origin(), room)
                    .inflate(0, 5, 0);
            level.getEntitiesOfClass(
                            net.minecraft.world.entity.Entity.class,
                            box,
                            e -> e instanceof PedestalEntity
                                    || e.getTags()
                                    .contains(
                                            PedestalEntity.DISPLAY_TAG))
                    .forEach(
                            net.minecraft.world.entity.Entity::discard);
            RunEndGameTests.restore(view.data(),
                    before);
            data().clear();
            level.setChunkForced(
                    chunk().getX() >> 4,
                    chunk().getZ() >> 4, false);
        }

        BlockPos chunk() {
            return BlockPos.containing(
                    DungeonBuilder.roomCenter(
                            view.origin(),
                            room));
        }
    }
}
