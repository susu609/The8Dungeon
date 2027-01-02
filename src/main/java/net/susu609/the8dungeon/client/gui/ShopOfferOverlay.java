package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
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
import net.susu609.the8dungeon.keyword.PanelPlace;
import net.susu609.the8dungeon.world.item.RuneItem;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;

import java.util.List;

/**
 * Full details of the shop offer or boss
 * Relic under the crosshair, as item + shop
 * tooltips that hang next to it in the room.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ShopOfferOverlay {
    /** Blocks. Farther than the buying reach, so a player can browse without walking up to every item. */
    private static final double LOOK_RANGE = 6;
    /**
     * Size of a tooltip pixel in blocks, like a
     * sign that hangs next to the item.
     */
    private static final float PIXEL = 0.006F;
    /**
     * Smallest size of a tooltip pixel in real
     * pixels: smaller text is not readable.
     */
    private static final float READABLE = 1.5F;
    private static final float LARGEST = 0.8F;
    /**
     * Half the size of a shown item.
     */
    private static final float ITEM = 0.45F;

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
        boolean shown = isOffer(offer);
        if (!shown &&
                !(stack.getItem() instanceof RuneItem))
            return;
        // Only where a click reaches it.
        if (mc.hitResult instanceof EntityHitResult)
            InteractHint.draw(graphics,
                    mc.font);
        // A found Rune is not explained here.
        if (!shown) return;
        int price = DungeonShop.priceOf(offer.getCustomName());
        List<Component> side = price == 0
                ? List.of() :
                ShopTooltip.buying(price,
                ShopPurchase.gold(
                        mc.player.getInventory()),
                false);
        draw(graphics, offer, stack, side,
                (float) mc.getWindow()
                        .getGuiScale());
    }

    /**
     * Next to the item in the world, larger
     * when the player is near.
     */
    private static void draw(
            GuiGraphics graphics, Entity offer,
            ItemStack stack,
            List<Component> cost,
            float guiScale) {
        WorldToScreen.Spot spot =
                WorldToScreen.find(graphics,
                        offer.getBoundingBox()
                                .getCenter());
        if (spot == null) return;
        float half = ITEM * spot.perBlock();
        float smallest =
                Math.min(1,
                        READABLE / guiScale);
        OfferPanel.draw(graphics, stack, cost,
                new PanelPlace.Item(
                        spot.x() - half,
                        spot.y() - half,
                        spot.x() + half,
                        spot.y() + half),
                Mth.clamp(
                        PIXEL * spot.perBlock(),
                        smallest,
                        Math.max(smallest,
                                LARGEST)));
    }

    /** The offer in the line of sight, null if a block or another entity is in front of it. */
    private static Interaction lookedAt(Minecraft mc, LocalPlayer player, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        HitResult block = player.pick(LOOK_RANGE, partialTick, false);
        Vec3 end = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), eye.distanceToSqr(
                        end));
        if (hit == null) return null;
        Entity target =
                hit.getEntity() instanceof PedestalEntity pedestal
                        ?
                        pedestal.shownHitbox() :
                        hit.getEntity();
        return target instanceof Interaction offer ?
                offer : null;
    }

    /**
     * Has a price or is a Relic of the boss.
     */
    private static boolean isOffer(
            Entity hitbox) {
        return DungeonShop.priceOf(
                hitbox.getCustomName()) > 0 ||
                isRelicChoice(hitbox);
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
