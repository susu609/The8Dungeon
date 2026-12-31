package net.susu609.the8dungeon.effect;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundEffectStacksPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * A MobEffect whose amplifier is a stack counter (stacks = amplifier + 1).
 *
 * Rules (server side only):
 * 1. Receiving the effect again adds its stacks instead of replacing it
 *    (vanilla keeps only the higher amplifier).
 * 2. Every decayTicks: {@link #onDecayTick} runs with the current stacks,
 *    then one stack is removed.
 * 3. At 0 stacks the effect is removed.
 *
 * Only subclasses of this class are touched; vanilla effects are unchanged.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public class StackingMobEffect extends MobEffect {
    private final int maxStacks;
    private final int decayTicks;

    public StackingMobEffect(MobEffectCategory category, int color,
                             int maxStacks, int decayTicks) {
        super(category, color);
        // amplifier is stored as a byte in NBT/packets: keep <= 256
        this.maxStacks = Math.max(1, Math.min(256, maxStacks));
        this.decayTicks = Math.max(1, decayTicks);
    }

    /**
     * Vanilla swirl particles of this effect
     * . Effects with their own
     * visuals (Burn) turn them off; the HUD
     * icon always stays.
     */
    private boolean vanillaParticles = true;

    /**
     * Hides vanilla potion particles for
     * this effect only.
     */
    public StackingMobEffect hideVanillaParticles() {
        this.vanillaParticles = false;
        return this;
    }

    public boolean showsVanillaParticles() {
        return vanillaParticles;
    }

    public int maxStacks() {
        return maxStacks;
    }

    public int decayTicks() {
        return decayTicks;
    }

    /** Called once per decay period, before one stack is removed. */
    protected void onDecayTick(LivingEntity entity, int stacks) {
    }

    // ---- helpers ----

    public static int getStacks(LivingEntity entity,
                                StackingMobEffect effect) {
        MobEffectInstance inst = entity.getEffect(effect);
        return inst == null ? 0 : inst.getAmplifier() + 1;
    }

    /**
     * Adds stacks (capped at maxStacks). The
     * running decay timer goes on, else fast
     * hits would put the damage off forever.
     */
    public static void addStacks(LivingEntity entity,
                                 StackingMobEffect effect, int amount) {
        if (entity.level().isClientSide || amount <= 0) return;
        MobEffectInstance old =
                entity.getEffect(effect);
        replace(entity, effect,
                getStacks(entity, effect) + amount,
                old == null ? effect.fullTimer()
                        : old.getDuration());
    }

    /**
     * Stacks a player causes. A mob they
     * kill counts as killed by this player.
     */
    public static void addStacks(
            LivingEntity entity,
            StackingMobEffect effect,
            int amount,
            Player by) {
        addStacks(entity, effect, amount);
        entity.setLastHurtByPlayer(by);
    }

    /**
     * True while setStacks swaps the
     * instance (its Remove is not a real
     * removal).
     */
    private static boolean settingStacks;

    /**
     * Sets the stack count and restarts the
     * decay timer; 0 or less removes the
     * effect.
     */
    public static void setStacks(LivingEntity entity,
                                 StackingMobEffect effect, int stacks) {
        replace(entity, effect, stacks,
                effect.fullTimer());
    }

    private static void replace(
            LivingEntity entity,
            StackingMobEffect effect,
            int stacks, int timer) {
        if (entity.level().isClientSide) return;
        stacks = Math.min(stacks, effect.maxStacks);
        int before = getStacks(entity, effect);
        // remove first, so the Applicable check below sees no old
        // instance and the re-add is not merged again
        settingStacks = true;
        try {
            entity.removeEffect(effect);
            if (stacks > 0)
                entity.addEffect(
                        effect.instance(
                                stacks, timer));
        } finally {
            settingStacks = false;
        }
        int after = getStacks(entity, effect);
        if (after != before)
            sync(entity, effect, after);
    }

    /**
     * Sends the stack count to every player
     * tracking the entity (and the
     * entity itself), so client visuals can
     * scale with it. Vanilla does
     * not sync effects of non-player entities.
     */
    private static void sync(
            LivingEntity entity,
            StackingMobEffect effect,
            int stacks) {
        Susu609Mod.PACKET_HANDLER.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(
                        () -> entity),
                new ClientboundEffectStacksPacket(
                        entity.getId(), effect,
                        stacks));
    }

    private int fullTimer() {
        // +1: the instance is replaced when 1 tick is left (see decay)
        return decayTicks + 1;
    }

    private MobEffectInstance instance(
            int stacks, int timer) {
        return new MobEffectInstance(this, timer,
                stacks - 1, false,
                vanillaParticles, true);
    }

    // ---- events ----

    /**
     * Milk, /effect clear, etc.: tell
     * clients the stacks are gone.
     */
    @SubscribeEvent
    public static void onRemove(
            MobEffectEvent.Remove e) {
        LivingEntity entity = e.getEntity();
        if (settingStacks ||
                entity.level().isClientSide
                ||
                !(e.getEffect() instanceof StackingMobEffect effect))
            return;
        sync(entity, effect, 0);
    }

    /**
     * First addEffect (no instance yet) does
     * not go through setStacks.
     */
    @SubscribeEvent
    public static void onAdded(
            MobEffectEvent.Added e) {
        LivingEntity entity = e.getEntity();
        if (settingStacks ||
                entity.level().isClientSide
                || !(e.getEffectInstance()
                .getEffect() instanceof StackingMobEffect effect))
            return;
        sync(entity, effect,
                e.getEffectInstance()
                        .getAmplifier() + 1);
    }

    /**
     * A player starts seeing an entity: send
     * its current stacks.
     */
    @SubscribeEvent
    public static void onStartTracking(
            PlayerEvent.StartTracking e) {
        if (!(e.getTarget() instanceof LivingEntity living)
                ||
                !(e.getEntity() instanceof ServerPlayer player))
            return;
        for (MobEffectInstance inst :
                living.getActiveEffects()) {
            if (inst.getEffect() instanceof StackingMobEffect effect)
                Susu609Mod.PACKET_HANDLER.send(
                        PacketDistributor.PLAYER.with(
                                () -> player),
                        new ClientboundEffectStacksPacket(
                                living.getId(),
                                effect,
                                inst.getAmplifier() +
                                        1));
        }
    }

    /** Turns a second addEffect (potion, command, mob attack...) into a stack add. */
    @SubscribeEvent
    public static void onApplicable(MobEffectEvent.Applicable e) {
        LivingEntity entity = e.getEntity();
        MobEffectInstance added = e.getEffectInstance();
        if (entity.level().isClientSide
                || !(added.getEffect() instanceof StackingMobEffect effect)
                || !entity.hasEffect(effect)) return;
        e.setResult(Event.Result.DENY);
        addStacks(entity, effect, added.getAmplifier() + 1);
    }

    /**
     * Runs before LivingEntity.tickEffects in the same tick, so the effect
     * map is not being iterated and can be changed safely.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent e) {
        LivingEntity entity = e.getEntity();
        if (!entity.level().isClientSide)
            decay(entity);
    }

    /**
     * One tick of the stacks alone, for an
     * entity that skips this tick
     * (SlowedTime).
     */
    public static void tickPaused(
            LivingEntity entity) {
        decay(entity);
        for (MobEffectInstance inst :
                List.copyOf(
                        entity.getActiveEffects())) {
            if (inst.getEffect() instanceof StackingMobEffect)
                inst.tick(entity, () -> {
                });
        }
    }

    private static void decay(
            LivingEntity entity) {
        List<MobEffectInstance> due = null;
        for (MobEffectInstance inst : entity.getActiveEffects()) {
            if (inst.getEffect() instanceof StackingMobEffect
                    && inst.getDuration() <= 1) {
                if (due == null) due = new ArrayList<>();
                due.add(inst);
            }
        }
        if (due == null) return;
        for (MobEffectInstance inst : due) {
            StackingMobEffect effect = (StackingMobEffect) inst.getEffect();
            int stacks = inst.getAmplifier() + 1;
            // Vanilla forgets the player after
            // 5 seconds, stacks can last
            // longer.
            if (entity.getKillCredit() instanceof Player player)
                entity.setLastHurtByPlayer(
                        player);
            effect.onDecayTick(entity, stacks);
            if (entity.isAlive())
                setStacks(entity, effect, stacks - 1);
        }
    }
}
