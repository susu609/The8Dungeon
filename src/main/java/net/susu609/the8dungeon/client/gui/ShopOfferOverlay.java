package net.susu609.the8dungeon.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonShop;
import net.susu609.the8dungeon.dungeon.ShopPurchase;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.List;

/**
 * Full details of the shop offer or boss
 * Relic under the crosshair, as item + shop
 * tooltips. In the room only prices are shown.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ShopOfferOverlay {
    /** Blocks. Farther than the buying reach, so a player can browse without walking up to every item. */
    private static final double LOOK_RANGE = 6;
    /** Puts the top of the tooltips at the height of the crosshair. */
    private static final int BELOW = 12;

    private ShopOfferOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "shop_offer", ShopOfferOverlay::render);
    }

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = gui.getMinecraft();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) return;
        Interaction offer = lookedAt(mc, mc.player, partialTick);
        if (offer == null) return;
        ItemStack stack = shownItem(offer);
        if (stack.isEmpty()) return;
        int price = DungeonShop.priceOf(offer.getCustomName());
        List<Component> side = price == 0
                ?
                List.of(Component.translatable(
                                PedestalEntity.RELIC_KEY)
                        .withStyle(
                                ChatFormatting.GREEN))
                : ShopTooltip.buying(price,
                ShopPurchase.gold(
                        mc.player.getInventory()),
                false,
                "shop.susu609.tip.right_click");
        ShopTooltip.draw(graphics, stack, side,
                width / 2, height / 2 + BELOW);
    }

    /** The offer in the line of sight, null if a block or another entity is in front of it. */
    private static Interaction lookedAt(Minecraft mc, LocalPlayer player, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        HitResult block = player.pick(LOOK_RANGE, partialTick, false);
        Vec3 end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), eye.distanceToSqr(end));
        return hit != null && hit.getEntity() instanceof Interaction offer
                && (DungeonShop.priceOf(
                offer.getCustomName()) > 0 ||
                isRelicChoice(offer)) ? offer :
                null;
    }

    private static boolean isRelicChoice(
            Entity hitbox) {
        return hitbox.getCustomName() != null
                && hitbox.getCustomName()
                .getContents() instanceof TranslatableContents name
                && name.getKey()
                .equals(PedestalEntity.RELIC_KEY);
    }

    /** The displayed item inside the hitbox. Tags stay on the server, so it is found by place. */
    private static ItemStack shownItem(Entity offer) {
        return offer.level().getEntitiesOfClass(Display.ItemDisplay.class, offer.getBoundingBox()).stream()
                .findFirst().map(display -> display.getSlot(0).get()).orElse(ItemStack.EMPTY);
    }
}
