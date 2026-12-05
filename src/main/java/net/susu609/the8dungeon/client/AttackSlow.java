package net.susu609.the8dungeon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonClientState;

/**
 * Khoảng hở sau mỗi đòn đánh: nhân nhỏ lại
 * input di chuyển trong vài tick.
 * Không đụng thuộc tính MOVEMENT_SPEED nên
 * FOV không bị zoom. Chỉ chạy ở client.
 * Input thấp hơn 0,8 cũng khiến người chơi
 * không bật lại sprint được trong lúc chậm.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class AttackSlow {
    private static final int TICKS = 10;
            // 0,5 giây
    private static final float FACTOR = 0.6F;
            // còn 60% tốc độ (chậm 40%)
    private static int left;

    private AttackSlow() {
    }

    @SubscribeEvent
    public static void onAttack(
            AttackEntityEvent event) {
        LocalPlayer p =
                Minecraft.getInstance().player;
        if (p == null ||
                event.getEntity() != p ||
                DungeonClientState.layout() ==
                        null) return;
        left =
                TICKS;        // đánh tiếp
        // thì đếm lại
        p.setSprinting(false);
    }

    @SubscribeEvent
    public static void onTick(
            TickEvent.ClientTickEvent event) {
        if (event.phase ==
                TickEvent.Phase.END && left > 0)
            left--;
    }

    @SubscribeEvent
    public static void onInput(
            MovementInputUpdateEvent event) {
        if (left <= 0 || event.getEntity() !=
                Minecraft.getInstance().player)
            return;
        event.getInput().forwardImpulse *=
                FACTOR;
        event.getInput().leftImpulse *= FACTOR;
    }
}
