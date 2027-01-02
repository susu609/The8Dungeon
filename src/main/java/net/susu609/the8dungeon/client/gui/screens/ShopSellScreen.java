package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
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
import net.susu609.the8dungeon.client.gui.OfferPanel;
import net.susu609.the8dungeon.client.gui.ShopTooltip;
import net.susu609.the8dungeon.dungeon.ShopOffers;
import net.susu609.the8dungeon.dungeon.ShopOffers.Offer;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.init.ModMenusRegistry;
import net.susu609.the8dungeon.keyword.PanelPlace;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Goods of the shop in slots on the left
 * (click = buy). Sell box on top, player inventory
 * below, like a chest. "Move loot" moves the
 * loot up, "Sell" sells the box.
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
    /** Goods panel left of the sell box: groups of
     * vanilla slots, 4 per line. */
    private static final int SLOT = 18,
            GOODS_COLS = 4,
            GOODS_W = GOODS_COLS * SLOT + 16,
            GOODS_H = 142;

    /** Title at (x, y) of the panel, slots below. */
    private record Group(ShopOffers.Kind kind, int x,
                         int y) {
        Component title() {
            return Component.translatable(
                    "screen.susu609.shop.kind." +
                            kind.name().toLowerCase(
                                    Locale.ROOT));
        }
    }

    private static final List<Group> GROUPS = List.of(
            new Group(ShopOffers.Kind.RELIC, 0, 18),
            new Group(ShopOffers.Kind.RUNE,
                    2 * SLOT, 18),
            new Group(ShopOffers.Kind.WEAPON, 0, 48),
            new Group(ShopOffers.Kind.ITEM, 0, 78));
    private final List<OfferSlot> goods =
            new ArrayList<>();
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
        // Center goods and inventory together.
        if (!menu.offers().isEmpty())
            leftPos = (width - imageWidth + GOODS_W)
                    / 2;
        goods.clear();
        for (Group group : GROUPS) addGroup(group);
        all = addRenderableWidget(btn(
                "screen.susu609.shop.all",
                ShopSellMenu.ALL,
                leftPos + imageWidth - 112, 52));
        sell = addRenderableWidget(btn(
                "screen.susu609.shop.sell",
                ShopSellMenu.SELL,
                leftPos + imageWidth - 58, 50));
    }

    /** Slots of one kind, in lines of GOODS_COLS. */
    private void addGroup(Group group) {
        int n = 0;
        for (int i = 0; i < menu.offers().size(); i++) {
            if (menu.offers().get(i).kind !=
                    group.kind()) continue;
            goods.add(addRenderableWidget(
                    new OfferSlot(i,
                            goodsX() + group.x() +
                                    n % GOODS_COLS * SLOT,
                            topPos + group.y() + 10 +
                                    n / GOODS_COLS *
                                            SLOT)));
            n++;
        }
    }

    private int goodsX() {
        return leftPos - GOODS_W + 7;
    }

    private Button btn(String t, int id, int x,
                       int w) {
        return Button.builder(
                        Component.translatable(t),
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
        panel(g, x, y, imageWidth, imageHeight);
        if (!menu.offers().isEmpty())
            panel(g, x - GOODS_W, y, GOODS_W - 2,
                    GOODS_H);
        Set<Integer> dead = new HashSet<>();
        for (ShopSellMenu.Lot l : menu.lots())
            if (!l.quote().sellable())
                dead.addAll(l.slots());
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            slot(g, x + s.x - 1, y + s.y - 1,
                    dead.contains(i) ? SLOT_RED :
                            SLOT_GRAY);
        }
        all.active = menu.slots.stream().skip(
                        ShopSellMenu.SIZE)
                .anyMatch(this::movable);
        sell.active = menu.total() > 0;
    }

    private static final int SLOT_GRAY = 0xFF8B8B8B,
            SLOT_RED = 0xFFB06060,
            SLOT_SOLD = 0xFF6A6A6A;

    private static void slot(GuiGraphics g, int x,
                             int y, int color) {
        g.fill(x, y, x + SLOT, y + SLOT, 0xFF373737);
        g.fill(x + 1, y + 1, x + SLOT, y + SLOT,
                0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + SLOT - 1,
                y + SLOT - 1, color);
    }

    private static void panel(GuiGraphics g, int x,
                              int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1,
                0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 2, y + 2,
                0xFFFFFFFF);
    }

    private int playerGold() {
        int n = 0;
        for (Slot s : menu.slots)
            if (s.container instanceof Inventory &&
                    s.getItem().is(ShopPrices.CURRENCY))
                n += s.getItem().getCount();
        return n;
    }

    /** Else a click on the goods would throw the
     * carried item away. */
    @Override
    protected boolean hasClickedOutside(
            double mx, double my, int left, int top,
            int button) {
        return super.hasClickedOutside(mx, my, left,
                top, button) &&
                (menu.offers().isEmpty() ||
                        mx < left - GOODS_W ||
                        mx >= left || my < top ||
                        my >= top + GOODS_H);
    }

    /** Item tooltip + what the shop pays. */
    @Override
    protected void renderTooltip(
            @NotNull GuiGraphics g, int mx, int my) {
        if (!menu.getCarried().isEmpty()) return;
        if (hoveredSlot != null &&
                hoveredSlot.hasItem())
            ShopTooltip.draw(g, hoveredSlot.getItem(),
                    ShopTooltip.selling(
                            hoveredSlot.getItem()),
                    mx, my);
        for (OfferSlot slot : goods)
            if (slot.isHovered())
                slot.renderTip(g);
    }

    /** One offer in a slot. Click = buy; off when
     * sold, red when too expensive. */
    private final class OfferSlot
            extends AbstractButton {
        private final int index;

        private OfferSlot(int index, int x, int y) {
            super(x, y, SLOT, SLOT,
                    menu.offers().get(index).stack
                            .getHoverName());
            this.index = index;
        }

        private Offer offer() {
            return menu.offers().get(index);
        }

        @Override
        public void onPress() {
            click(ShopSellMenu.BUY + index);
        }

        @Override
        protected void renderWidget(
                @NotNull GuiGraphics g, int mx,
                int my, float pt) {
            boolean sold = menu.isSold(index);
            boolean cheap =
                    playerGold() >= offer().price;
            active = !sold && cheap;
            int x = getX(), y = getY();
            slot(g, x, y, sold ? SLOT_SOLD : cheap ?
                    SLOT_GRAY : SLOT_RED);
            if (!sold) {
                g.renderItem(offer().stack,
                        x + 1, y + 1);
                g.renderItemDecorations(font,
                        offer().stack, x + 1, y + 1);
            }
            if (isHovered || isFocused())
                renderSlotHighlight(g, x + 1, y + 1,
                        0);
        }

        private void renderTip(GuiGraphics g) {
            OfferPanel.draw(g, offer().stack,
                    ShopTooltip.buying(offer().price,
                            playerGold(),
                            menu.isSold(index)),
                    new PanelPlace.Item(getX(),
                            getY(),
                            getX() + width,
                            getY() + height),
                    1F);
        }

        @Override
        protected void updateWidgetNarration(
                @NotNull NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** Mirrors the server's ALL rule. */
    private boolean movable(Slot s) {
        return s.hasItem() &&
                !(s.container instanceof Inventory pi
                        && s.getContainerSlot() ==
                        pi.selected) &&
                ShopPrices.isLoot(s.getItem());
    }

    @Override
    protected void renderLabels(
            @NotNull GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        if (!menu.offers().isEmpty()) {
            g.drawString(font, Component.translatable(
                            "screen.susu609.shop.goods"),
                    7 - GOODS_W, titleLabelY, 0x404040,
                    false);
            for (Group group : GROUPS)
                g.drawString(font, group.title(),
                        7 - GOODS_W + group.x(),
                        group.y(), 0x606060, false);
            g.drawString(font, Component.translatable(
                            "screen.susu609.shop.have",
                            playerGold()), 7 - GOODS_W,
                    GOODS_H - 14, 0x806000, false);
        }
        int gold = menu.total();
        g.drawString(font, Component.translatable(
                        "screen.susu609.shop.receive",
                        gold), 8,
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
