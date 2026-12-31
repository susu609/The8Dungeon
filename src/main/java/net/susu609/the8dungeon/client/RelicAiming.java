package net.susu609.the8dungeon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.relic.AimZone;
import net.susu609.the8dungeon.relic.RelicCharge;
import net.susu609.the8dungeon.relic.RelicItem;

/**
 * Use key on a Relic that has an
 * {@link AimZone}: a click shows the zone
 * and the next click runs the Relic;
 * holding shows the zone until the key is
 * let go, which runs it. Attacking or
 * switching items cancels.
 * <p>
 * Client only. The server just receives the
 * usual "use item" once the player decides.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class RelicAiming {
    /**
     * Held at least this long, letting go
     * runs the Relic; shorter is a click.
     */
    private static final int HOLD_TICKS = 5;

    /**
     * The current press of the use key.
     * SPENT: it did its job, the game's key
     * repeat is ignored.
     */
    private enum Press {NONE, AIMING, SPENT}

    private static Press press = Press.NONE;
    private static int heldTicks;
    /**
     * Hand and slot of the Relic being
     * aimed; no hand means not aiming.
     */
    private static InteractionHand hand;
    private static int slot;
    private static RelicItem relic;

    private RelicAiming() {
    }

    /**
     * Zone to draw, null when not aiming.
     */
    public static AimZone zone() {
        return hand == null ? null :
                relic.aimZone();
    }

    public static InteractionHand hand() {
        return hand;
    }

    @SubscribeEvent
    public static void onKey(
            InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack()) cancel();
        LocalPlayer player =
                Minecraft.getInstance().player;
        if (!event.isUseItem() ||
                player == null ||
                player.isSpectator()) return;
        if (!(player.getItemInHand(
                        event.getHand())
                .getItem() instanceof RelicItem held)
                || held.aimZone() == null)
            return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (press == Press.NONE)
            press(player, event.getHand(),
                    held);
    }

    @SubscribeEvent
    public static void onClientTick(
            TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        Minecraft mc = Minecraft.getInstance();
        if (hand != null && !canKeepAiming(mc))
            cancel();
        if (press == Press.NONE) return;
        heldTicks++;
        if (mc.options.keyUse.isDown()) return;
        if (press == Press.AIMING &&
                heldTicks > HOLD_TICKS) run();
        press = Press.NONE;
    }

    private static void press(
            LocalPlayer player,
            InteractionHand usedHand,
            RelicItem held) {
        press = Press.SPENT;
        if (hand == usedHand) {
            run();
            return;
        }
        if (useTarget(player, usedHand)) return;
        if (!isReady(player,
                player.getItemInHand(
                        usedHand))) {
            // The server answers with the
            // reason.
            Minecraft.getInstance().gameMode.useItem(
                    player, usedHand);
            return;
        }
        aim(player.getInventory().selected,
                usedHand, held);
    }

    private static void aim(int usedSlot,
                            InteractionHand usedHand,
                            RelicItem held) {
        press = Press.AIMING;
        heldTicks = 0;
        hand = usedHand;
        slot = usedSlot;
        relic = held;
    }

    private static void run() {
        InteractionHand usedHand = hand;
        cancel();
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.useItem(mc.player,
                usedHand);
        mc.gameRenderer.itemInHandRenderer.itemUsed(
                usedHand);
    }

    private static void cancel() {
        if (hand == null) return;
        hand = null;
        relic = null;
        if (press == Press.AIMING)
            press = Press.SPENT;
    }

    private static boolean canKeepAiming(
            Minecraft mc) {
        LocalPlayer player = mc.player;
        return player != null &&
                player.isAlive() &&
                mc.screen == null
                &&
                player.getInventory().selected ==
                        slot &&
                player.getItemInHand(hand)
                        .is(relic);
    }

    private static boolean isReady(
            LocalPlayer player,
            ItemStack stack) {
        return RelicCharge.roomsLeft(stack) ==
                0 && !player.getCooldowns()
                .isOnCooldown(stack.getItem());
    }

    /**
     * Doors, chests, pedestals and merchants
     * come first, in the order of Minecraft
     * .startUseItem.
     */
    private static boolean useTarget(
            LocalPlayer player,
            InteractionHand usedHand) {
        InteractionResult result = interact(
                Minecraft.getInstance(), player,
                usedHand);
        if (result.shouldSwing())
            player.swing(usedHand);
        return result.consumesAction();
    }

    private static InteractionResult interact(
            Minecraft mc, LocalPlayer player,
            InteractionHand usedHand) {
        HitResult target = mc.hitResult;
        if (target instanceof EntityHitResult hit) {
            InteractionResult result =
                    mc.gameMode.interactAt(
                            player,
                            hit.getEntity(),
                            hit, usedHand);
            return result.consumesAction() ?
                    result :
                    mc.gameMode.interact(player,
                            hit.getEntity(),
                            usedHand);
        }
        if (target instanceof BlockHitResult hit &&
                hit.getType() ==
                        HitResult.Type.BLOCK)
            return mc.gameMode.useItemOn(player,
                    usedHand, hit);
        return InteractionResult.PASS;
    }
}
