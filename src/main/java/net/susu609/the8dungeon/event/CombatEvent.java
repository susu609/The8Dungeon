package net.susu609.the8dungeon.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.event.TickEvent;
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

    // Khoảng hở sau mỗi đòn đánh: chậm 40%
    // trong 10 tick (0,5 giây) để quái kịp
    // phản công.
    private static final java.util.UUID
            SLOW_ID = java.util.UUID.fromString(
            "5b0c1d0e-7a41-4c2a-9a55" +
                    "-1f3c8e2d6b01");
    private static final String SLOW_KEY =
            "susu609_attack_slow";
    private static final int SLOW_TICKS = 10;
    private static final double SLOW_AMOUNT =
            -0.4D;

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
            return;
        }

        applyAttackSlow(player);
    }

    private static void applyAttackSlow(
            ServerPlayer player) {
        AttributeInstance speed =
                player.getAttribute(
                        Attributes.MOVEMENT_SPEED);
        if (speed == null) return;

        if (speed.getModifier(SLOW_ID) ==
                null) {
            speed.addTransientModifier(
                    new AttributeModifier(
                            SLOW_ID,
                            "susu609:attack_slow",
                            SLOW_AMOUNT,
                            AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        player.setSprinting(false);
        player.getPersistentData()
                .putInt(SLOW_KEY,
                        SLOW_TICKS);   //
        // đánh tiếp thì đếm lại
    }

    @SubscribeEvent
    public static void onPlayerTick(
            TickEvent.PlayerTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.END ||
                !(event.player instanceof ServerPlayer player))
            return;

        int left = player.getPersistentData()
                .getInt(SLOW_KEY);
        if (left <= 0) return;

        player.getPersistentData()
                .putInt(SLOW_KEY, left - 1);
        if (left == 1) {
            AttributeInstance speed =
                    player.getAttribute(
                            Attributes.MOVEMENT_SPEED);
            if (speed != null)
                speed.removeModifier(SLOW_ID);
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
