package net.susu609.the8dungeon.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.effect.StackingMobEffect;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import net.susu609.the8dungeon.relic.WornWhetstone;
import net.susu609.the8dungeon.rune.RuneStacks;
import net.susu609.the8dungeon.stat.EntityResources;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import net.susu609.the8dungeon.world.combat.MeleeCover;
import net.susu609.the8dungeon.world.entity.GraveKnight;
import net.susu609.the8dungeon.world.torch.TorchBurn;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public class CombatEvent {
    /**
     * Burn stacks a lit torch adds on a
     * valid on-hit.
     */
    private static final int TORCH_BURN_STACKS =
            1;
    private static final Map<Player, Swing>
            SWINGS = new WeakHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (!(event.getTarget() instanceof LivingEntity target)) {
            return;
        }

        if (!target.isAlive()) return;

        // The client already drops this click;
        // the server decides.
        if (DungeonView.isPlaying(player) &&
                MeleeCover.blocks(player,
                        target)) {
            event.setCanceled(true);
            return;
        }

        // On-hit works everywhere; the
        // stamina cost below only in the
        // dungeon.
        recordSwing(player, target);

        if (!payStamina(player)) {
            event.setCanceled(true);
            SWINGS.remove(player);
            return;   // no swing happened
        }

        // A real direct swing, even if it is
        // later blocked or deals 0 damage.
        // DoT/indirect damage never gets here.
        if (target instanceof GraveKnight knight) {
            knight.onPlayerAttack();
        }
    }

    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity().getLastHurtByMob() instanceof Player) {
            event.setStrength(event.getStrength() * 0.1F);    // quái chỉ lùi 10%
        }
    }

    @SubscribeEvent
    public static void onCriticalHit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (!DungeonView.isPlaying(player)) return;

        event.setResult(Event.Result.DENY);
    }

    /**
     * Takes the stamina cost of one swing.
     * False: not enough. Free outside the
     * dungeon.
     */
    private static boolean payStamina(
            ServerPlayer player) {
        if (!DungeonView.isPlaying(player))
            return true;
        float cost =
                CombatDamage.attackStaminaCost(
                        player, getAttackCost(
                                player.getMainHandItem()));
        return EntityResources.consumeStamina(
                player, cost);
    }

    /**
     * Stores whether this swing started at
     * 100% cooldown. Called once per swing.
     */
    private static void recordSwing(
            ServerPlayer player,
            LivingEntity target) {
        // 0.5F is the same partial tick
        // vanilla passes in Player.attack
        boolean charged =
                player.getAttackStrengthScale(
                        0.5F) >= 1.0F;
        SWINGS.put(player, new Swing(
                player.level().getGameTime(),
                charged,
                target, new HashSet<>()));
    }

    /**
     * Last listener on the final damage
     * (after armor, absorption, shield and
     * immunity):
     * if it is still > 0 here, the hit
     * really lands, so on-hit effects may
     * apply.
     * Only direct melee damage counts
     * (DamageTypes.PLAYER_ATTACK with the
     * player as
     * direct entity): projectiles, thorns
     * and effect damage (Burn, Bleeding)
     * never match.
     */
    @SubscribeEvent(
            priority = EventPriority.LOWEST)
    public static void onDamage(
            LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide ||
                event.getAmount() <= 0F) return;
        ServerPlayer player = meleeAttacker(
                event.getSource());
        if (player == null) return;
        Swing swing = currentSwing(player);
        if (swing == null) return;

        // On-hit first, so the hit that
        // breaks the torch still burns.
        ItemStack weapon =
                player.getMainHandItem();
        applyOnHitOnce(player, target, weapon,
                swing);
        wearTorch(player, target, weapon,
                swing);
    }

    /**
     * The player whose direct melee hit this
     * is, else null.
     */
    private static @Nullable ServerPlayer meleeAttacker(
            DamageSource source) {
        return source.is(
                DamageTypes.PLAYER_ATTACK)
                &&
                source.getDirectEntity() instanceof ServerPlayer player ?
                player : null;
    }

    /**
     * The swing the player started in this
     * tick, else null.
     */
    private static @Nullable Swing currentSwing(
            ServerPlayer player) {
        Swing swing = SWINGS.get(player);
        return swing != null &&
                swing.gameTime() ==
                        player.level()
                                .getGameTime() ?
                swing : null;
    }

    /**
     * Full cooldown, once per target per swing
     * (sweep targets count separately).
     */
    private static void applyOnHitOnce(
            ServerPlayer player,
            LivingEntity target,
            ItemStack weapon, Swing swing) {
        if (!swing.charged() || !swing.hitIds()
                .add(target.getId())) return;
        RuneStacks.onValidHit(player, target);
        WornWhetstone.onChargedHit(player,
                target);
        applyOnHit(player, target, weapon);
    }

    /**
     * Durability: one wear per landed swing on
     * the main target, charged or not.
     */
    private static void wearTorch(
            ServerPlayer player,
            LivingEntity target,
            ItemStack weapon, Swing swing) {
        if (target != swing.mainTarget() ||
                !TorchBurn.isTorchItem(weapon)
                ||
                player.getAbilities().instabuild)
            return;
        if (!TorchBurn.wearOnHit(player))
            return;
        player.level().playSound(null,
                player.blockPosition(),
                SoundEvents.ITEM_BREAK,
                SoundSource.PLAYERS, 0.8F,
                1.0F);
    }

    /**
     * All on-hit effects of the weapon. Add
     * new weapon effects here.
     */
    private static void applyOnHit(
            ServerPlayer player,
            LivingEntity target,
            ItemStack weapon) {
        if (weapon.is(
                Items.TORCH)) {   // lit
            // torch only
            StackingMobEffect.addStacks(target,
                    ModMobEffectsRegistry.BURN.get(),
                    TORCH_BURN_STACKS, player);
        }
    }

    /**
     * The melee swing a player is doing
     * right now (server side).
     * Player.attack runs AttackEntityEvent,
     * then resets the attack cooldown, then
     * calls
     * target.hurt: so the cooldown is read
     * in onAttack (before the reset) and the
     * result is used in onDamage (after the
     * damage is confirmed), all in the same
     * tick.
     */
    private record Swing(long gameTime,
                         boolean charged,
                         LivingEntity mainTarget,
                         Set<Integer> hitIds) {
    }

    private static float getAttackCost(ItemStack stack) {
        if (stack.isEmpty()) return 1F;

        if (stack.getItem() instanceof SwordItem) {
            return 2F;
        }

        if (stack.getItem() instanceof AxeItem) {
            return 3F;
        }

        return 2F;
    }
}
