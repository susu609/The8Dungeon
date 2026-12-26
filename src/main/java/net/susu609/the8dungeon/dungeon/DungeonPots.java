package net.susu609.the8dungeon.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.world.level.block.entity.PropEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Breakable dungeon pots (vanilla
 * DECORATED_POT, instant break).
 * <p>
 * Only exception to the "no block breaking"
 * rule (OnPlayerEventBreakSpeedEvent).
 * Server only: the break is cancelled, the
 * pot is removed WITHOUT vanilla drops
 * (no pot item, so it cannot be re-placed or
 * farmed), then:
 * 2% small hostile Slime (fixed, LCK has no
 * effect), else the loot table
 * {@link #LOOT} rolled with luck = LCK - 5
 * (5 = default stat, so a normal player
 * gets exactly 45 empty / 35 currency / 10
 * recovery / 8 material out of 98).
 * Pots are placed once when the dungeon is
 * built (DungeonAutoBuild only builds when
 * no saved dungeon exists), so a broken pot
 * never comes back.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class DungeonPots {

    public static final ResourceLocation LOOT =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "gameplay/dungeon_pot");
    /**
     * Tag on pot slimes: no drops, no XP, 1
     * damage while tiny (see mixin ModSlime)
     * . No room tag, so rooms ignore it.
     */
    public static final String SLIME_TAG =
            "susu609_pot_slime";
    static final double SLIME_CHANCE = 0.02;
    private static final double BASE_LUCK = 5;

    private DungeonPots() {
    }

    public static boolean isPot(
            BlockState state) {
        return state.is(Blocks.DECORATED_POT);
    }

    /**
     * Decorative dungeon plants: breakable,
     * drop nothing (see onBreak).
     */
    public static boolean isPlant(
            BlockState state) {
        return state.is(Blocks.GRASS) ||
                state.is(Blocks.TALL_GRASS)
                || state.is(
                Blocks.BROWN_MUSHROOM) ||
                state.is(Blocks.RED_MUSHROOM);
    }

    /**
     * The only blocks a player may break in
     * the dungeon
     * (OnPlayerEventBreakSpeedEvent).
     */
    public static boolean isBreakable(
            BlockState state) {
        return isPot(state) || isPlant(state);
    }

    /**
     * Dungeon floor block (stone at FLOOR_Y)
     * : plants on it survive without dirt
     * and in any light.
     */
    public static boolean isDungeonFloor(
            BlockState state, BlockPos pos) {
        return pos.getY() ==
                DungeonBuilder.FLOOR_Y &&
                state.is(Blocks.STONE);
    }

    @SubscribeEvent
    public static void onBreak(
            BlockEvent.BreakEvent event) {
        if (isPlant(event.getState())
                &&
                event.getLevel() instanceof ServerLevel plantLevel) {
            event.setCanceled(
                    true);   // no drops
            // (seeds, mushrooms)
            breakPlant(plantLevel,
                    event.getPos(),
                    event.getPlayer());
            return;
        }
        if (!isPot(event.getState()) ||
                !(event.getLevel() instanceof ServerLevel level)
                ||
                !(event.getPlayer() instanceof ServerPlayer player))
            return;
        event.setCanceled(
                true);                                  // no vanilla drops
        shatter(level, event.getPos(), player);
    }

    /**
     * Particles and sound, no drops. The other
     * half of tall grass turns to air through
     * its own shape update, also without drops.
     */
    private static void breakPlant(
            ServerLevel level,
            BlockPos pos,
            @Nullable Entity breaker) {
        level.destroyBlock(pos, false, breaker);
    }

    /**
     * Breaks a pot the dungeon way: no pot
     * item, 2% slime, else {@link #LOOT}.
     * player is null for an explosion; luck
     * is then the default (LCK 5 -> 0).
     */
    static void shatter(ServerLevel level,
                        BlockPos pos,
                        @Nullable ServerPlayer player) {
        level.destroyBlock(pos, false,
                player);                   //
        // break particles + break sound
        level.playSound(null, pos,
                SoundEvents.DECORATED_POT_SHATTER,
                SoundSource.BLOCKS, 1F, 1F);
        Vec3 c = Vec3.atBottomCenterOf(pos);
        if (level.random.nextDouble() <
                SLIME_CHANCE) {
            spawnSlime(level, c);
            return;
        }
        LootTable table =
                level.getServer().getLootData()
                        .getLootTable(LOOT);
        LootParams.Builder params =
                new LootParams.Builder(level)
                        .withParameter(
                                LootContextParams.ORIGIN,
                                c);
        if (player != null)
            params.withParameter(
                            LootContextParams.THIS_ENTITY,
                            player)
                    .withLuck((float) (
                            player.getAttributeValue(
                                    ModAttributesRegistry.LCK.get()) -
                                    BASE_LUCK));
        table.getRandomItems(params.create(
                        LootContextParamSets.CHEST),
                stack -> level.addFreshEntity(
                        new ItemEntity(level,
                                c.x, c.y + 0.3,
                                c.z, stack)));
    }

    /**
     * Room mob explosions (creepers) keep the
     * vanilla blast, damage and knockback but
     * never break dungeon structure: walls,
     * floor, obstacles. Gates and pedestals
     * (PropEntity) are not pushed. Pots and
     * plants still break, the same way as by
     * hand (no pot item, pot loot); block
     * containers break as vanilla.
     */
    @SubscribeEvent
    public static void onDetonate(
            ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) ||
                event.getExplosion()
                        .getExploder() ==
                        null ||
                !RoomTag.isRoomMob(
                        event.getExplosion()
                                .getExploder()))
            return;
        event.getAffectedEntities().removeIf(
                e -> e instanceof PropEntity);
        if (!event.getExplosion()
                .interactsWithBlocks())
            return;                                     // mobGriefing off
        event.getAffectedBlocks().removeIf(
                pos -> !breaksAsVanilla(level,
                        pos));
    }

    /**
     * One block in a room mob's blast. Pots and
     * plants break here, the dungeon way; true
     * leaves the block to the vanilla
     * explosion.
     */
    private static boolean breaksAsVanilla(
            ServerLevel level, BlockPos pos) {
        BlockState state =
                level.getBlockState(pos);
        if (isPot(state)) {
            shatter(level, pos, null);
            return false;
        }
        if (isPlant(state)) {
            breakPlant(level, pos, null);
            return false;
        }
        return level.getBlockEntity(
                pos) instanceof Container;
    }

    public static void spawnSlime(
            ServerLevel level, Vec3 c) {
        Slime slime =
                EntityType.SLIME.create(level);
        if (slime == null) return;
        slime.moveTo(c.x, c.y, c.z,
                level.random.nextFloat() * 360F,
                0F);
        slime.setSize(1,
                false);                                  // smallest; size 1 never splits
        slime.getAttribute(
                        Attributes.MAX_HEALTH)
                .setBaseValue(4);
        slime.getAttribute(
                        Attributes.ATTACK_DAMAGE)
                .setBaseValue(1);
        slime.setHealth(4);
        slime.addTag(SLIME_TAG);
        level.addFreshEntity(slime);
    }

    @SubscribeEvent
    public static void onDrops(
            LivingDropsEvent event) {
        if (event.getEntity().getTags()
                .contains(SLIME_TAG))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onXp(
            LivingExperienceDropEvent event) {
        if (event.getEntity().getTags()
                .contains(SLIME_TAG))
            event.setCanceled(true);
    }
}
