package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.rune.RuneStacks;

/**
 * Sharpens the weapon for the next fight: every fully charged hit there adds Bleeding.
 * Used during a fight, it waits for the one after it.
 * <p>
 * Saved on the player as the room of the fight it was used in (NO_ROOM between fights), so leaving the
 * game keeps it.
 */
public final class WornWhetstone {
    public static final int BLEEDING_STACKS = 1;
    private static final String TAG = "susu609_whetstone_used_in";
    private static final int NO_ROOM = -1;

    private WornWhetstone() {
    }

    public static boolean activate(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (DungeonView.of(player.serverLevel()) == null) return RelicItem.refuse(player, "dungeon_only");
        if (data.contains(TAG)) return RelicItem.refuse(player, "already_sharp");
        DungeonLayout.Room fight = RuneStacks.combatRoom(player);
        data.putInt(TAG, fight == null ? NO_ROOM : fight.id());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS,
                1F, 1.2F);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1, player.getZ(), 8,
                0.3, 0.2, 0.3, 0.1);
        RelicItem.tell(player, "sharpened");
        return true;
    }

    /** A fully charged melee hit landed (CombatEvent). */
    public static void onChargedHit(ServerPlayer player, LivingEntity target) {
        if (!player.getPersistentData().contains(TAG) || !RuneStacks.isCombatHit(player, target)) return;
        DungeonLayout.Room fight = RuneStacks.combatRoom(player);
        if (fight == null || fight.id() == player.getPersistentData().getInt(TAG)) return;
        StackingMobEffect.addStacks(target, ModMobEffectsRegistry.BLEEDING.get(), BLEEDING_STACKS);
    }

    /** Called by RoomCombat: the fight after the use is over, or the wait for it begins. */
    public static void onRoomClear(ServerPlayer player, int room) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(TAG)) return;
        if (data.getInt(TAG) == room) data.putInt(TAG, NO_ROOM);
        else data.remove(TAG);
    }
}
