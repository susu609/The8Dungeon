package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.rune.RuneStacks;

/**
 * Enchants the weapon for the fight it is
 * used in: every On Hit there adds Bleeding.
 * Any weapon works, as the
 * stone itself is in the hand when it is used.
 * <p>
 * Saved on the player as the room of that
 * fight, so leaving the game keeps it.
 */
public final class WornWhetstone {
    public static final int BLEEDING_STACKS = 1;
    private static final String TAG =
            "susu609_whetstone_room";

    private WornWhetstone() {
    }

    public static boolean activate(ServerPlayer player) {
        DungeonLayout.Room fight = RuneStacks.combatRoom(player);
        if (fight == null)
            return RelicItem.refuse(player,
                    "combat_only");
        if (isActive(player, fight))
            return RelicItem.refuse(player,
                    "already_sharp");
        player.getPersistentData()
                .putInt(TAG, fight.id());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS,
                1F, 1.2F);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1, player.getZ(), 8,
                0.3, 0.2, 0.3, 0.1);
        RelicItem.tell(player, "sharpened");
        return true;
    }

    private static boolean isActive(
            ServerPlayer player,
            DungeonLayout.Room fight) {
        CompoundTag data =
                player.getPersistentData();
        return data.contains(TAG) &&
                data.getInt(TAG) == fight.id();
    }

    /** A fully charged melee hit landed (CombatEvent). */
    public static void onChargedHit(ServerPlayer player, LivingEntity target) {
        DungeonLayout.Room fight = RuneStacks.combatRoom(player);
        if (fight == null ||
                !isActive(player, fight) ||
                !RuneStacks.isCombatHit(player,
                        target)) return;
        StackingMobEffect.addStacks(target,
                ModMobEffectsRegistry.BLEEDING.get(),
                BLEEDING_STACKS, player);
    }

    /**
     * Called by RoomCombat: the fight is over.
     */
    public static void onRoomClear(
            ServerPlayer player) {
        player.getPersistentData().remove(TAG);
    }
}
