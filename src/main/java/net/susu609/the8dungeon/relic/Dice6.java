package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Rerolls what the room has on display (pedestals and shop): a Rune turns into another Rune, a Relic into
 * another Relic. Never touches what a player owns.
 */
public final class Dice6 {

    private Dice6() {
    }

    public static boolean activate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        DungeonView view = DungeonView.of(level);
        if (view == null) return RelicItem.refuse(player, "dungeon_only");
        DungeonLayout.Room room = view.roomAtChunk(player.chunkPosition().x, player.chunkPosition().z);
        if (room == null) return RelicItem.refuse(player, "nothing_to_reroll");
        int rerolled = rerollPedestals(player, DungeonBuilder.roomBox(view.origin(), room))
                + DungeonShop.reroll(player, view, room);
        if (rerolled == 0) return RelicItem.refuse(player, "nothing_to_reroll");
        level.playSound(null, player.blockPosition(), SoundEvents.BONE_BLOCK_HIT, SoundSource.PLAYERS, 1.5F, 1.4F);
        return true;
    }

    /**
     * Pedestals in the box that now show
     * another Rune or Relic.
     */
    public static int rerollPedestals(ServerPlayer player,
                                      AABB box) {
        int rerolled =
                rerollBossRelics(player, box);
        for (PedestalEntity pedestal : player.level().getEntitiesOfClass(PedestalEntity.class, box,
                p -> !p.runeId().isEmpty())) {
            RuneDefinition next = otherRune(player, pedestal.runeId(), rune -> true);
            if (next == null) continue;
            pedestal.changeRune(player.serverLevel(), next.id());
            puff(player.serverLevel(), pedestal);
            rerolled++;
        }
        return rerolled;
    }

    /**
     * The new Relics differ from each other,
     * from the old ones, and from what the
     * player owns.
     */
    private static int rerollBossRelics(
            ServerPlayer player, AABB box) {
        List<PedestalEntity> pedestals =
                player.level()
                        .getEntitiesOfClass(
                                PedestalEntity.class,
                                box,
                                p -> !p.relic()
                                        .isEmpty());
        List<Item> taken = new ArrayList<>(
                pedestals.stream()
                        .map(p -> p.relic()
                                .getItem())
                        .toList());
        int rerolled = 0;
        for (PedestalEntity pedestal :
                pedestals) {
            RelicItem next =
                    pick(player.getRandom(),
                            RelicItem.all()
                                    .stream()
                                    .filter(relic ->
                                            !taken.contains(
                                                    relic) &&
                                                    !BossReward.owns(
                                                            player,
                                                            relic))
                                    .toList());
            if (next == null) break;
            taken.add(next);
            pedestal.placeRelic(
                    player.serverLevel(),
                    new ItemStack(next));
            puff(player.serverLevel(),
                    pedestal);
            rerolled++;
        }
        return rerolled;
    }

    /** A Rune the player does not own yet, never the current one; null if there is none. */
    public static RuneDefinition otherRune(ServerPlayer player, String current, Predicate<RuneDefinition> allowed) {
        List<String> owned = PlayerRunes.get(player);
        return pick(player.getRandom(), RuneRegistry.all().stream().filter(allowed)
                .filter(rune -> !rune.id().equals(current) && !owned.contains(rune.id())).toList());
    }

    public static RelicItem otherRelic(ServerPlayer player, RelicItem current) {
        return pick(player.getRandom(), RelicItem.all().stream().filter(relic -> relic != current).toList());
    }

    private static <T> T pick(RandomSource random, List<T> pool) {
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    private static void puff(ServerLevel level, PedestalEntity pedestal) {
        level.sendParticles(ParticleTypes.POOF, pedestal.getX(), pedestal.getY() + pedestal.getBbHeight() + 0.5,
                pedestal.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
    }
}
