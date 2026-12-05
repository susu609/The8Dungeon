package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Interaction;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Chuột trái vào Interaction của Rune -> tìm
 * bệ sở hữu hitbox đó và trao Rune.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RunePickupHandler {
    private RunePickupHandler() {
    }

    @SubscribeEvent
    public static void onAttack(
            AttackEntityEvent e) {
        if (!(e.getTarget() instanceof Interaction hit) ||
                !hit.getTags().contains(
                        PedestalEntity.DISPLAY_TAG))
            return;
        e.setCanceled(true);
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        for (PedestalEntity ped : hit.level()
                .getEntitiesOfClass(
                        PedestalEntity.class,
                        hit.getBoundingBox()
                                .inflate(1.5)))
            if (ped.ownsHitbox(hit.getUUID())) {
                ped.takeRune(p);
                return;
            }
        hit.discard();   // hitbox mồ côi (bệ
        // đã mất)
    }
}
