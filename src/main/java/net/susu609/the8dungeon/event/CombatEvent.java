package net.susu609.the8dungeon.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.stat.EntityResources;
import net.susu609.the8dungeon.world.combat.CombatDamage;

@Mod.EventBusSubscriber
public class CombatEvent {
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (!DungeonView.isPlaying(player)) return;

        if (!(event.getTarget() instanceof LivingEntity target)) {
            return;
        }

        if (!target.isAlive()) return;

        float cost =
                CombatDamage.attackStaminaCost(
                        player, getAttackCost(
                                player.getMainHandItem()));

        if (!EntityResources.consumeStamina(player, cost)) {
            event.setCanceled(true);
        }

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
