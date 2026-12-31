package net.susu609.the8dungeon.relic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.init.ModParticlesRegistry;

/** Fires a spark in a straight line: Burn on the first enemy. A miss still costs mana. */
public final class EmberWand {
    public static final int BURN_STACKS = 4;
    public static final int MANA = 6;
    public static final int RANGE = 12;

    private EmberWand() {
    }

    public static boolean activate(ServerPlayer player) {
        if (!RelicItem.payMana(player, MANA)) return false;
        RelicTargets.Aim aim = RelicTargets.aim(player, RANGE);
        showBolt(player, aim.end());
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
                0.6F, 1.4F);
        if (aim.enemy() != null)
            StackingMobEffect.addStacks(
                    aim.enemy(),
                    ModMobEffectsRegistry.BURN.get(),
                    BURN_STACKS, player);
        return true;
    }

    /**
     * One EMBER_BOLT particle; with a count
     * of 0 its velocity is sent as it is,
     * here the whole way.
     */
    private static void showBolt(
            ServerPlayer player, Vec3 end) {
        InteractionHand hand =
                player.getMainHandItem()
                        .is(ModItemsRegistry.EMBER_WAND.get())
                        ?
                        InteractionHand.MAIN_HAND :
                        InteractionHand.OFF_HAND;
        Vec3 from = RelicTargets.hand(player,
                player.getEyePosition(),
                player.getLookAngle(), hand);
        Vec3 way = end.subtract(from);
        player.serverLevel().sendParticles(
                ModParticlesRegistry.EMBER_BOLT.get(),
                from.x, from.y, from.z, 0,
                way.x, way.y, way.z, 1);
    }
}
