package net.susu609.the8dungeon.rune;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.jetbrains.annotations.Nullable;

/**
 * Runes that act on an event: damage dealt,
 * damage taken, healing. Rules follow
 * RuneDefinition (effect + mode + params),
 * never a rune id; a combination without a
 * rule does nothing. Attributes are in
 * RuneStats, stacks of a fight in RuneStacks.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RuneEffects {

    private RuneEffects() {
    }

    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onHurt(
            LivingHurtEvent e) {
        if (e.getEntity().level()
                .isClientSide()) return;
        if (e.getSource()
                .is(DamageTypes.PLAYER_ATTACK)
                && e.getSource()
                .getDirectEntity() instanceof ServerPlayer attacker) {
            applyOffense(attacker, e);
        }
        if (e.getEntity() instanceof ServerPlayer target)
            applyDefense(target, e);
    }

    @SubscribeEvent
    public static void onKill(
            LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer dead)
            RuneStacks.resetCombat(dead);
        if (killer(e) instanceof ServerPlayer p
                &&
                e.getEntity() instanceof Mob mob
                && DungeonView.isPlaying(p) &&
                RoomTag.isRoomMob(mob)) {
            applyHealing(p, RuneMode.KILL);
        }
    }

    /**
     * Burn and Bleeding have no attacker:
     * their kill belongs to the player who
     * hurt the mob last.
     */
    private static @Nullable Entity killer(
            LivingDeathEvent e) {
        Entity attacker =
                e.getSource().getEntity();
        return attacker != null ? attacker :
                e.getEntity().getKillCredit();
    }

    /**
     * Called by RoomCombat for each player
     * in the cleared room.
     */
    public static void onRoomClear(
            ServerPlayer p) {
        applyHealing(p, RuneMode.ROOM_CLEAR);
    }

    private static void applyOffense(
            ServerPlayer p, LivingHurtEvent e) {
        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() ==
                    RuneEffectType.DAMAGE)
                e.setAmount(
                        (float) (e.getAmount() *
                                damageFactor(p,
                                        e.getEntity(),
                                        d)));
        }
    }

    private static double damageFactor(
            ServerPlayer p, LivingEntity target,
            RuneDefinition d) {
        double percent = d.param("percent");
        return switch (d.mode()) {
            case LOW_ENEMY -> isBelow(target,
                    d.param("threshold")) ?
                    1 + percent : 1;
            case STACKING ->
                    RuneStacks.isCombatHit(p,
                            target)
                            ? 1 + percent *
                            RuneStacks.getStacks(
                                    p, d.id()) :
                            1;
            default -> 1;
        };
    }

    private static void applyDefense(
            ServerPlayer p, LivingHurtEvent e) {
        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() !=
                    RuneEffectType.REDUCTION) continue;
            boolean active = switch (d.mode()) {
                case PASSIVE -> true;
                case LOW_SELF -> isBelow(p,
                        d.param("threshold"));
                default -> false;
            };
            if (active) e.setAmount(
                    (float) (e.getAmount() *
                            (1 -
                                    d.param("percent"))));
        }
    }

    private static void applyHealing(
            ServerPlayer p, RuneMode mode) {
        if (!p.isAlive()) return;
        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() !=
                    RuneEffectType.HEAL ||
                    d.mode() != mode) continue;
            float amount =
                    (float) (d.param("amount") +
                            p.getMaxHealth() *
                                    d.param("percent"));
            if (Float.isFinite(amount) &&
                    amount > 0) p.heal(amount);
        }
    }

    /**
     * Product of the PASSIVE runes of this
     * effect: (1 + percent) each, or
     * (1 - percent) for a reduction.
     */
    public static double passiveMultiplier(
            LivingEntity entity,
            RuneEffectType effect,
            boolean reduction) {
        if (!(entity instanceof ServerPlayer p))
            return 1.0D;
        double multiplier = 1.0D;
        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() != effect ||
                    d.mode() !=
                            RuneMode.PASSIVE)
                continue;
            double percent = d.param("percent");
            multiplier *= reduction ?
                    Math.max(0.0,
                            1.0 - percent) :
                    1.0 + percent;
        }
        return multiplier;
    }

    private static boolean isBelow(
            LivingEntity entity,
            double healthShare) {
        return entity.getHealth() <
                entity.getMaxHealth() *
                        healthShare;
    }
}
