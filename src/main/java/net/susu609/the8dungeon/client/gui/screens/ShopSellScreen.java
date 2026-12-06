package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Selling list in vanilla colors: one row
 * per sellable stack (icon, name, count,
 * price). Click toggles, wheel scrolls,
 * "Bán" sells. Prices shown here are only
 * a preview: the server recomputes them.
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

    private static final int ROWS = 7, ROW_H = 20,
            LIST_X = 8, LIST_Y = 18,
            LIST_W = 152;
    private int scroll;
    private Button sell;

    public ShopSellScreen(ShopSellMenu menu,
                          Inventory inv,
                          Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = LIST_Y + ROWS * ROW_H + 30;
    }

    @Override
    protected void init() {
        super.init();
        sell = addRenderableWidget(Button.builder(
                        Component.literal("Bán"),
                        b -> click(ShopSellMenu.SELL))
                .bounds(leftPos + imageWidth - 58,
                        topPos + imageHeight - 25,
                        50, 20).build());
    }

    /** Same id locally and on the server,
     * so both selections stay equal. */
    private void click(int id) {
        if (minecraft == null ||
                minecraft.gameMode == null ||
                minecraft.player == null) return;
        menu.clickMenuButton(minecraft.player, id);
        minecraft.gameMode
                .handleInventoryButtonClick(
                        menu.containerId, id);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g,
                            float pt, int mx,
                            int my) {
        int x = leftPos, y = topPos;
        // Vanilla panel: light gray with
        // white/dark bevel.
        g.fill(x, y, x + imageWidth,
                y + imageHeight, 0xFF000000);
        g.fill(x + 1, y + 1, x + imageWidth - 1,
                y + imageHeight - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + imageWidth - 2,
                y + 2, 0xFFFFFFFF);
        g.fill(x + LIST_X - 1, y + LIST_Y - 1,
                x + LIST_X + LIST_W + 8,
                y + LIST_Y + ROWS * ROW_H + 1,
                0xFF373737);
        g.fill(x + LIST_X, y + LIST_Y,
                x + LIST_X + LIST_W + 7,
                y + LIST_Y + ROWS * ROW_H,
                0xFF8B8B8B);
        List<Integer> rows = menu.rows();
        scroll = Mth.clamp(scroll, 0,
                Math.max(0, rows.size() - ROWS));
        Inventory inv = minecraft.player
                .getInventory();
        for (int r = 0; r < ROWS &&
                r + scroll < rows.size(); r++) {
            int slot = rows.get(r + scroll);
            ItemStack s = inv.items.get(slot);
            ShopPrices.Quote q =
                    ShopPrices.quote(s);
            int ry = y + LIST_Y + r * ROW_H;
            boolean on = menu.selected
                    .contains(slot);
            boolean hover = mx >= x + LIST_X &&
                    mx < x + LIST_X + LIST_W &&
                    my >= ry && my < ry + ROW_H;
            g.fill(x + LIST_X + 1, ry + 1,
                    x + LIST_X + LIST_W - 1,
                    ry + ROW_H - 1, on ? 0xFF5B8C3A
                            : hover ? 0xFFA0A0A0
                            : 0xFF9A9A9A);
            g.renderItem(s, x + LIST_X + 2, ry + 2);
            g.renderItemDecorations(font, s,
                    x + LIST_X + 2, ry + 2);
            g.drawString(font, font.plainSubstrByWidth(
                            s.getHoverName().getString(),
                            90), x + LIST_X + 22, ry + 6,
                    0xFFFFFF);
            String price = q.sellable()
                    ? (q.consume() == 1 ? "" :
                    q.consume() + "→") + q.gold() + "G"
                    : "cần " + q.perGold();
            g.drawString(font, price,
                    x + LIST_X + LIST_W - 4 -
                            font.width(price),
                    ry + 6, q.sellable() ? 0xFFD700
                            : 0xFF7070);
        }
        // Scrollbar thumb.
        if (rows.size() > ROWS) {
            int h = ROWS * ROW_H, th = Math.max(10,
                    h * ROWS / rows.size());
            int ty = (h - th) * scroll /
                    (rows.size() - ROWS);
            g.fill(x + LIST_X + LIST_W + 1,
                    y + LIST_Y + ty,
                    x + LIST_X + LIST_W + 6,
                    y + LIST_Y + ty + th, 0xFFFFFFFF);
        }
        sell.active = menu.total() > 0;
    }

    @Override
    protected void renderLabels(
            @NotNull GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0x404040,
                false);
        g.drawString(font, menu.rows().isEmpty()
                        ? "Không có gì để bán"
                        : "Tổng: " + menu.total() + " G",
                8, imageHeight - 19, 0x404040, false);
    }

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx,
                                double my,
                                int button) {
        int r = (int) Math.floor(
                (my - topPos - LIST_Y) / ROW_H);
        if (button == 0 && mx >= leftPos + LIST_X &&
                mx < leftPos + LIST_X + LIST_W &&
                r >= 0 && r < ROWS) {
            List<Integer> rows = menu.rows();
            if (r + scroll < rows.size()) {
                click(rows.get(r + scroll));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx,
                                 double my,
                                 double delta) {
        scroll -= (int) Math.signum(delta);
        return true;
    }
}
