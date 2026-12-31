package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * A burst of speed that fades to nothing. Meanwhile nothing slows the player: neither Slowness nor the
 * slow walk after an own attack (client AttackSlow).
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class SwiftstepBoots {
    public static final int SECONDS = 6;
    public static final int BONUS_PERCENT = 40;
    private static final int TICKS = SECONDS * 20;
    /** Every change is a packet, so the speed fades in small steps. */
    private static final int STEP_TICKS = 4;
    private static final UUID SPEED_ID = UUID.fromString("6b0f0a56-6d0e-4a53-9a43-6f0c8f0d5c11");
    private static final Map<Player, Long> UNTIL = new WeakHashMap<>();

    private SwiftstepBoots() {
    }

    public static boolean activate(ServerPlayer player) {
        UNTIL.put(player, player.level().getGameTime() + TICKS);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        setBonus(player, TICKS);
        player.level().playSound(null, player.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.PLAYERS,
                1F, 1.3F);
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(),
                8, 0.2, 0.05, 0.2, 0.03);
        return true;
    }

    /** Works on both sides: the speed modifier is synced to the client. */
    public static boolean isActive(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.getModifier(SPEED_ID) != null;
    }

    /** Speed bonus for the ticks left; none at 0. */
    private static void setBonus(Player player, long ticksLeft) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SPEED_ID);
        if (ticksLeft <= 0) return;
        double bonus = BONUS_PERCENT / 100.0 * ticksLeft / TICKS;
        speed.addTransientModifier(new AttributeModifier(SPEED_ID, "Swiftstep Boots", bonus,
                AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) return;
        Long until = UNTIL.get(event.player);
        if (until == null) return;
        long left = until - event.player.level().getGameTime();
        if (left > 0 && left % STEP_TICKS != 0) return;
        setBonus(event.player, left);
        if (left <= 0) UNTIL.remove(event.player);
    }

    @SubscribeEvent
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect() == MobEffects.MOVEMENT_SLOWDOWN
                && event.getEntity() instanceof Player player && isActive(player))
            event.setResult(Event.Result.DENY);
    }
}
