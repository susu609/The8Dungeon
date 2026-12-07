package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;

/**
 * Sell box on top, player inventory below,
 * like a chest. "Đưa hết" moves every
 * sellable item up, "Bán" sells the box.
 * Slots that would earn nothing are tinted
 * red. The total is a preview; the server
 * recomputes it on SELL.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public class ShopSellScreen
        extends AbstractContainerScreen<ShopSellMenu> {
    @SubscribeEvent
    public static void onClientSetup(
            FMLClientSetupEvent e) {
        e.enqueueWork(() -> MenuScreens.register(
                ModMenusRegistry.SHOP_SELL.get(),
                ShopSellScreen::new));
    }

    private static final int BOX_BOTTOM =
            18 + ShopSellMenu.ROWS * 18,
            BTN_Y = BOX_BOTTOM + 4;
    private Button sell, all;

    public ShopSellScreen(ShopSellMenu menu,
                          Inventory inv,
                          Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = ShopSellMenu.INV_Y + 58 + 24;
        inventoryLabelY = ShopSellMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        all = addRenderableWidget(btn("Đưa hết",
                ShopSellMenu.ALL,
                leftPos + imageWidth - 112, 52));
        sell = addRenderableWidget(btn("Bán",
                ShopSellMenu.SELL,
                leftPos + imageWidth - 58, 50));
    }

    private Button btn(String t, int id, int x,
                       int w) {
        return Button.builder(
                        Component.literal(t),
                        b -> click(id))
                .bounds(x, topPos + BTN_Y, w, 20)
                .build();
    }

    /** Only the server changes the box. */
    private void click(int id) {
        if (minecraft == null ||
                minecraft.gameMode == null) return;
        minecraft.gameMode
                .handleInventoryButtonClick(
                        menu.containerId, id);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g,
                            float pt, int mx,
                            int my) {
        int x = leftPos, y = topPos;
        // Vanilla panel: light gray, bevel.
        g.fill(x, y, x + imageWidth,
                y + imageHeight, 0xFF000000);
        g.fill(x + 1, y + 1, x + imageWidth - 1,
                y + imageHeight - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + imageWidth - 2,
                y + 2, 0xFFFFFFFF);
        Set<Integer> dead = new HashSet<>();
        for (ShopSellMenu.Lot l : menu.lots())
            if (!l.quote().sellable())
                dead.addAll(l.slots());
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18,
                    0xFF373737);
            g.fill(sx + 1, sy + 1, sx + 18,
                    sy + 18, 0xFFFFFFFF);
            g.fill(sx + 1, sy + 1, sx + 17,
                    sy + 17, dead.contains(i)
                            ? 0xFFB06060 : 0xFF8B8B8B);
        }
        all.active = menu.slots.stream().skip(
                        ShopSellMenu.SIZE)
                .anyMatch(this::movable);
        sell.active = menu.total() > 0;
    }

    /** Mirrors the server's ALL rule. */
    private boolean movable(Slot s) {
        return s.hasItem() &&
                !(s.container instanceof Inventory pi
                        && s.getContainerSlot() ==
                        pi.selected) &&
                ShopPrices.accepted(s.getItem());
    }

    @Override
    protected void renderLabels(
            @NotNull GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        int gold = menu.total();
        g.drawString(font, "Nhận: " + gold + " G", 8,
                BTN_Y + 6, gold > 0 ? 0x806000
                        : 0x404040, false);
    }

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
