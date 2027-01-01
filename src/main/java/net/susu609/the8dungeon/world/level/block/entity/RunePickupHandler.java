package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.BossReward;

/**
 * Chuột PHẢI (main hand) vào Interaction
 * của Rune -> tìm bệ sở hữu hitbox đó và
 * trao Rune. Server quyết định. Chuột trái
 * bị chặn và không làm gì.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RunePickupHandler {
    private RunePickupHandler() {}

    /** Tag chỉ có ở server -> client không
     * nhận ra hitbox, nhưng client vẫn gửi
     * gói tương tác lên server. */
    private static boolean isRuneHitbox(
            Entity e) {
        return e instanceof Interaction &&
                e.getTags().contains(
                        PedestalEntity.DISPLAY_TAG);
    }

    @SubscribeEvent
    public static void onInteract(
            PlayerInteractEvent.EntityInteract e) {
        if (!isRuneHitbox(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(
                InteractionResult.SUCCESS);
        // Off-hand: bỏ qua để không nhận 2 lần
        // trong một cú click.
        if (e.getHand() != InteractionHand.MAIN_HAND
                || !(e.getEntity() instanceof
                ServerPlayer p))
            return;
        pickup(p, (Interaction) e.getTarget());
    }

    /** Chuột trái: chặn, không nhận. */
    @SubscribeEvent
    public static void onAttack(
            AttackEntityEvent e) {
        if (isRuneHitbox(e.getTarget()))
            e.setCanceled(true);
    }

    static void pickup(ServerPlayer p,
                       Interaction hit) {
        for (PedestalEntity ped : hit.level()
                .getEntitiesOfClass(
                        PedestalEntity.class,
                        hit.getBoundingBox()
                                .inflate(1.5)))
            if (ped.ownsHitbox(hit.getUUID())) {
                if (ped.relic().isEmpty())
                    ped.takeRune(p);
                else BossReward.take(p, ped);
                return;
            }
        hit.discard();   // hitbox mồ côi (bệ
        // đã mất)
    }
}
