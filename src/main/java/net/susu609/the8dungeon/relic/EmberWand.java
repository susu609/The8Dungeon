package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;

/** Fires a spark in a straight line: Burn on the first enemy. A miss still costs mana. */
public final class EmberWand {
    public static final int BURN_STACKS = 4;
    public static final int MANA = 6;
    private static final double RANGE = 12;

    private EmberWand() {
    }

    public static boolean activate(ServerPlayer player) {
        if (!RelicItem.payMana(player, MANA)) return false;
        RelicTargets.Aim aim = RelicTargets.aim(player, RANGE);
        RelicParticles.line(player, aim.end(), ParticleTypes.FLAME);
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
                0.6F, 1.4F);
        if (aim.enemy() != null)
            StackingMobEffect.addStacks(
                    aim.enemy(),
                    ModMobEffectsRegistry.BURN.get(),
                    BURN_STACKS, player);
        return true;
    }
}
