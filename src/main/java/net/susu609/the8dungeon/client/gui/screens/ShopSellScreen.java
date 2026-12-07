package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Selling list in vanilla colors: one row
 * per item kind (icon, name, owned count,
 * unit price). Click selects, wheel
 * scrolls, -/+/MAX pick the quantity,
 * "Bán" sells. Everything shown is a
 * preview from the client's inventory and
 * the synced selection; the server
 * recomputes it all on SELL.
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

    /**
     * Kept across inventory updates: rows
     * are rebuilt every frame, only clamped.
     */
    private int scroll;    private static final int ROWS = 7, ROW_H = 20,
            LIST_X = 8, LIST_Y = 18,
            LIST_W = 152,
            CTRL_Y = LIST_Y + ROWS * ROW_H + 4;
    private Button sell, dec, inc, max;
    public ShopSellScreen(ShopSellMenu menu,
                          Inventory inv,
                          Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = CTRL_Y + 48;
    }

    private static String unit(
            ShopSellMenu.Group g) {
        if (g.lotGold() <= 0) return "0G";
        return g.lotSize() == 1
                ? g.lotGold() + "G"
                : g.lotSize() + "→" +
                g.lotGold() + "G";
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + 8, y =
                topPos + CTRL_Y;
        dec = addRenderableWidget(btn("-",
                ShopSellMenu.DEC, x, y, 20));
        inc = addRenderableWidget(btn("+",
                ShopSellMenu.INC, x + 62, y,
                20));
        max = addRenderableWidget(btn("MAX",
                ShopSellMenu.MAX, x + 86, y,
                30));
        sell = addRenderableWidget(btn("Bán",
                ShopSellMenu.SELL,
                leftPos + imageWidth - 58,
                topPos + imageHeight - 24, 50));
    }

    private Button btn(String t, int id, int x,
                       int y, int w) {
        return Button.builder(
                        Component.literal(t),
                        b -> click(id))
                .bounds(x, y, w, 20)
                .build();
    }

    /** Only the server changes the state;
     * the answer comes back as DataSlots. */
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
        List<ShopSellMenu.Group> rows =
                menu.groups();
        scroll = Mth.clamp(scroll, 0,
                Math.max(0, rows.size() -
                        ROWS));
        ShopSellMenu.Group sel =
                menu.selectedGroup();
        for (int r = 0; r < ROWS &&
                r + scroll < rows.size(); r++) {
            ShopSellMenu.Group row =
                    rows.get(r + scroll);
            ItemStack s = row.icon();
            int ry = y + LIST_Y + r * ROW_H;
            boolean on = row == sel ||
                    (sel != null && row.has(
                            menu.selectedSlot()));
            boolean hover = mx >= x + LIST_X &&
                    mx < x + LIST_X + LIST_W &&
                    my >= ry && my < ry + ROW_H;
            g.fill(x + LIST_X + 1, ry + 1,
                    x + LIST_X + LIST_W - 1,
                    ry + ROW_H - 1, on ? 0xFF5B8C3A
                            : hover ? 0xFFA0A0A0
                            : 0xFF9A9A9A);
            g.renderItem(s, x + LIST_X + 2, ry + 2);
            g.drawString(font, font.plainSubstrByWidth(
                            s.getHoverName().getString(),
                            78) + " x" + row.owned(),
                    x + LIST_X + 22, ry + 6,
                    0xFFFFFF);
            boolean ok = row.maxLots() > 0;
            String price = ok ? unit(row)
                    : "cần " + row.lotSize();
            g.drawString(font, price,
                    x + LIST_X + LIST_W - 4 -
                            font.width(price),
                    ry + 6,
                    ok ? 0xFFD700 : 0xFF7070);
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
        int maxLots = sel == null ? 0
                : sel.maxLots();
        int q = Math.min(menu.quantity(),
                maxLots);
        dec.active = q > 1;
        inc.active = q < maxLots;
        max.active = q < maxLots;
        sell.active = menu.total() > 0;
    }

    @Override
    protected void renderLabels(
            @NotNull GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0x404040,
                false);
        ShopSellMenu.Group sel =
                menu.selectedGroup();
        int q = sel == null ? 0 : Math.min(
                menu.quantity(), sel.maxLots());
        // Quantity in lots, and the items it
        // takes, between "-" and "+".
        String n = sel == null ? "-" : q *
                sel.lotSize() + "/" +
                sel.owned();
        g.drawCenteredString(font, n,
                8 + 20 + 21,
                CTRL_Y + 6, 0xFFFFFF);
        String info = menu.groups().isEmpty()
                ? "Không có gì để bán"
                : sel == null ? "Chọn một món"
                :
                "Nhận: " + menu.total() + " G";
        g.drawString(font, info, 8,
                imageHeight - 18, 0x404040,
                false);
    }

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        // Item tooltip on list hover.
        List<ShopSellMenu.Group> rows =
                menu.groups();
        int r = (int) Math.floor(
                (double) (my - topPos -
                        LIST_Y) / ROW_H);
        if (mx >= leftPos + LIST_X + 2 &&
                mx < leftPos + LIST_X + 18 &&
                r >= 0 && r < ROWS &&
                r + scroll < rows.size())
            g.renderTooltip(font,
                    rows.get(r + scroll).icon(),
                    mx, my);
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
            List<ShopSellMenu.Group> rows =
                    menu.groups();
            if (r + scroll < rows.size()) {
                // Any slot of the group: the
                // server finds the group again.
                click(rows.get(r + scroll)
                        .slots().get(0));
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
