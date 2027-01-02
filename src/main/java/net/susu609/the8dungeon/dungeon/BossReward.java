package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What follows the death of the boss:
 * silence, then pedestals with Relics one
 * after another, then the way
 * out ({@link BossExit}). Every player takes
 * one Relic; when all have, the others vanish.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class BossReward {
    /**
     * Ticks without anything after the boss
     * falls.
     */
    public static final int SILENCE = 50;
    /**
     * Ticks from one pedestal to the next.
     */
    public static final int GAP = 15;
    /**
     * Ticks from the last pedestal to the exit.
     */
    public static final int EXIT_DELAY = 30;
    /**
     * Choices of a single player; each
     * teammate adds one.
     */
    public static final int BASE_CHOICES = 3;
    private static final double SPACING = 3,
            MAX_ROW = 12;

    private BossReward() {
    }

    /**
     * Called once by RoomCombat.clear, after
     * fallen teammates are back.
     */
    static void start(ServerLevel level,
                      DungeonView view,
                      DungeonLayout.Room room) {
        if (view.layout().roleOf(room) !=
                DungeonLayout.Role.BOSS ||
                view.data().runOver()) return;
        List<ServerPlayer> party =
                participants(level);
        int players = Math.max(1, party.size());
        WorldRandom random = new WorldRandom(
                view.data().seed()).fork(
                        "boss_relics")
                .at(view.data().floor(),
                        room.id());
        BossRewardData.get(level)
                .begin(room.id(), players,
                        pickRelics(random,
                                party,
                                BASE_CHOICES +
                                        players -
                                        1));
    }

    static List<ServerPlayer> participants(
            ServerLevel level) {
        return level.players().stream()
                .filter(p -> p.isAlive() &&
                        FallenPlayers.isParticipant(
                                p)).toList();
    }

    /**
     * Different Relics. Those that someone
     * in the party owns only come when
     * nothing else is left.
     */
    public static List<String> pickRelics(
            WorldRandom random,
            Collection<ServerPlayer> party,
            int count) {
        List<RelicItem> fresh =
                new ArrayList<>(), owned =
                new ArrayList<>();
        for (RelicItem relic : RelicItem.all())
            (party.stream().anyMatch(
                    p -> owns(p, relic)) ?
                    owned : fresh).add(relic);
        List<String> out = new ArrayList<>();
        while (out.size() < count &&
                !(fresh.isEmpty() &&
                        owned.isEmpty())) {
            List<RelicItem> pool =
                    fresh.isEmpty() ? owned :
                            fresh;
            out.add(idOf(pool.remove(
                    random.nextInt(
                            pool.size()))));
        }
        return out;
    }

    public static boolean owns(
            ServerPlayer player, Item relic) {
        return player.getInventory()
                .countItem(relic) > 0;
    }

    private static String idOf(Item item) {
        return String.valueOf(
                ForgeRegistries.ITEMS.getKey(
                        item));
    }

    // ---------- The scene ----------

    @SubscribeEvent
    public static void onLevelTick(
            TickEvent.LevelTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.END ||
                !(event.level instanceof ServerLevel level)
                || level.dimension() !=
                Level.OVERWORLD) return;
        BossRewardData data =
                BossRewardData.get(level);
        if (!data.started()) return;
        DungeonView view =
                DungeonView.of(level);
        if (view == null ||
                view.data().runOver()) return;
        DungeonLayout.Room room =
                view.room(data.room());
        if (room == null) return;
        if (data.exitOpen())
            BossExit.tick(level, view, room);
        else advance(level, view, room, data);
    }

    /**
     * Waits while the room is not loaded.
     */
    private static void advance(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room,
            BossRewardData data) {
        if (!level.isPositionEntityTicking(
                BlockPos.containing(
                        DungeonBuilder.roomCenter(
                                view.origin(),
                                room))))
            return;
        int sinceSilence =
                data.nextTick() - SILENCE;
        int count = data.relics().size();
        if (data.shown() < count) {
            if (sinceSilence >=
                    data.shown() * GAP)
                showPedestal(level, view, room,
                        data);
        } else if (sinceSilence >=
                (count - 1) * GAP +
                        EXIT_DELAY) {
            BossExit.open(level, view, room);
            data.openExit();
        }
    }

    private static void showPedestal(
            ServerLevel level, DungeonView view,
            DungeonLayout.Room room,
            BossRewardData data) {
        int index = data.shown();
        data.showNext();
        ResourceLocation id =
                ResourceLocation.tryParse(
                        data.relics()
                                .get(index));
        Item relic = id == null ? null :
                ForgeRegistries.ITEMS.getValue(
                        id);
        PedestalEntity pedestal =
                ModEntitiesRegistry.PEDESTAL.get()
                        .create(level);
        if (!(relic instanceof RelicItem) ||
                pedestal == null) return;
        Vec3 at = pedestalPos(view, room, index,
                data.relics().size());
        pedestal.setPos(at.x, at.y, at.z);
        level.addFreshEntity(pedestal);
        pedestal.placeRelic(level,
                new ItemStack(relic));
        level.sendParticles(
                new BlockParticleOption(
                        ParticleTypes.BLOCK,
                        Blocks.STONE_BRICKS.defaultBlockState()),
                at.x, at.y + 0.5, at.z, 40, 0.5,
                0.4, 0.5, 0.05);
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.STONE_PLACE,
                SoundSource.BLOCKS, 1.2F, 0.7F);
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.BLOCKS,
                1F, 0.8F + 0.15F * index);
    }

    /**
     * A row across the middle of the room,
     * seen from the door.
     */
    public static Vec3 pedestalPos(
            DungeonView view,
            DungeonLayout.Room room, int index,
            int count) {
        double spacing = count < 2 ? 0 :
                Math.min(SPACING,
                        MAX_ROW / (count - 1));
        return fromCenter(view, room,
                0, (index - (count - 1) / 2.0) *
                        spacing);
    }

    /**
     * From the door towards the far wall.
     */
    private static Direction ahead(
            DungeonView view,
            DungeonLayout.Room room) {
        List<DungeonLayout.Exit> doors =
                view.layout().exitsOf(room);
        return switch (doors.isEmpty() ? 'S' :
                doors.get(0).side()) {
            case 'N' -> Direction.SOUTH;
            case 'E' -> Direction.WEST;
            case 'W' -> Direction.EAST;
            default -> Direction.NORTH;
        };
    }

    /**
     * As seen from the door: ahead blocks
     * from the middle of the room, right
     * blocks to the side.
     */
    private static Vec3 fromCenter(
            DungeonView view,
            DungeonLayout.Room room,
            double ahead,
            double right) {
        Direction forward = ahead(view, room),
                side = forward.getClockWise();
        return DungeonBuilder.roomCenter(
                        view.origin(), room)
                .add(forward.getStepX() *
                                ahead +
                                side.getStepX() * right,
                        0,
                        forward.getStepZ() *
                                ahead +
                                side.getStepZ() *
                                        right);
    }

    // ---------- Choosing ----------

    /**
     * Right click on a Relic pedestal.
     * False: the Relic stays.
     */
    public static boolean take(
            ServerPlayer player,
            PedestalEntity pedestal) {
        ServerLevel level =
                player.serverLevel();
        BossRewardData data =
                BossRewardData.get(level);
        if (pedestal.relic().isEmpty() ||
                !FallenPlayers.isParticipant(
                        player)) return false;
        if (data.hasTaken(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable(
                            "boss.susu609" +
                                    ".reward" +
                                    ".taken"),
                    true);
            return false;
        }
        ItemStack relic =
                pedestal.relic().copy();
        pedestal.clearRelic(level);
        ItemHandlerHelper.giveItemToPlayer(
                player, relic);
        data.take(player.getUUID());
        if (data.everyoneHasTaken())
            removeLeftovers(level, pedestal);
        return true;
    }

    private static void removeLeftovers(
            ServerLevel level,
            PedestalEntity taken) {
        AABB row = taken.getBoundingBox()
                .inflate(MAX_ROW + 1);
        for (PedestalEntity other :
                level.getEntitiesOfClass(
                PedestalEntity.class, row,
                p -> !p.relic().isEmpty())) {
            other.clearRelic(level);
            level.sendParticles(
                    ParticleTypes.POOF,
                    other.getX(), other.getY() +
                            other.getBbHeight() +
                            0.5,
                    other.getZ(), 12, 0.2, 0.2,
                    0.2, 0.02);
        }
    }
}
