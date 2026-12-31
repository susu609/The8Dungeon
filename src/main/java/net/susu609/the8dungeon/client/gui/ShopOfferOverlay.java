package net.susu609.the8dungeon.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
import net.susu609.the8dungeon.dungeon.ShopPrices;

import java.util.ArrayList;
import java.util.List;

/** Full details of the shop offer under the crosshair, as an item tooltip. In the room only prices are shown. */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ShopOfferOverlay {
    /** Blocks. Farther than the buying reach, so a player can browse without walking up to every item. */
    private static final double LOOK_RANGE = 6;
    private static final int MAX_WIDTH = 180;
    /** renderTooltip draws 12 px right of and 12 px above the point it gets. */
    private static final int TOOLTIP_RISE = 12;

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
        int x = width / 2;
        int textWidth = Mth.clamp(width - x - 24, 60, MAX_WIDTH);
        graphics.renderTooltip(mc.font, lines(mc, stack, offer.getCustomName()).stream()
                .flatMap(line -> mc.font.split(line, textWidth).stream()).toList(), x, height / 2 + TOOLTIP_RISE);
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
                && DungeonShop.isPrice(offer.getCustomName()) ? offer : null;
    }

    /** The displayed item inside the hitbox. Tags stay on the server, so it is found by place. */
    private static ItemStack shownItem(Entity offer) {
        return offer.level().getEntitiesOfClass(Display.ItemDisplay.class, offer.getBoundingBox()).stream()
                .findFirst().map(display -> display.getSlot(0).get()).orElse(ItemStack.EMPTY);
    }

    private static List<Component> lines(Minecraft mc, ItemStack stack, Component price) {
        List<Component> lines = new ArrayList<>(stack.getTooltipLines(mc.player, TooltipFlag.NORMAL));
        if (stack.getCount() > 1) lines.set(0, lines.get(0).copy().append(" ×" + stack.getCount()));
        if (stack.isDamageableItem()) lines.add(1, Component.translatable("shop.susu609.durability",
                Math.round(100 * ShopPrices.durability(stack))).withStyle(ChatFormatting.GRAY));
        lines.add(1, price);
        return lines;
    }
}
