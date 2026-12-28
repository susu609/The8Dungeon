package net.susu609.the8dungeon.client.gui.widget.inventory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * Parts of vanilla GUI textures the
 * inventory is
 * built from. They are read from the game, not
 * copied, so resource packs restyle this
 * screen too.
 */
public final class InventoryTheme {
    /**
     * The green book that opens the vanilla
     * recipe book.
     */
    public static final ResourceLocation
            BOOK_BUTTON =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/gui" +
                            "/recipe_button" +
                            ".png");
    public static final int SLOT = 18;
    public static final int BOOK_WIDTH = 147;
    public static final int BOOK_HEIGHT = 166;
    public static final int TAB_WIDTH = 35;
    public static final int TAB_HEIGHT = 27;
    public static final int SCROLL_WIDTH = 14;
    public static final int THUMB_WIDTH = 12;
    public static final int THUMB_HEIGHT = 15;
    private static final ResourceLocation
            INVENTORY =
            AbstractContainerScreen.INVENTORY_LOCATION;
    private static final ResourceLocation
            PANEL =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/gui" +
                            "/demo_background" +
                            ".png");
    private static final ResourceLocation BOOK =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/gui/recipe_book" +
                            ".png");
    private static final ResourceLocation
            CREATIVE_TABS =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/gui/container" +
                            "/creative_inventory/tabs.png");
    private static final ResourceLocation
            SCROLL_TRACK =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/gui/container" +
                            "/creative_inventory/tab_items.png");
    private static final int HIGHLIGHT =
            0x80FFFFFF;

    private InventoryTheme() {
    }

    public static void panel(GuiGraphics g,
                             int x, int y,
                             int w, int h) {
        g.blitNineSliced(PANEL, x, y, w, h, 5,
                248, 166, 0, 0);
    }

    public static void slot(GuiGraphics g,
                            int x, int y) {
        board(g, x, y, SLOT, SLOT);
    }

    /**
     * An item slot stretched to any size:
     * one plain gray board without grid lines.
     */
    public static void board(GuiGraphics g,
                             int x, int y,
                             int w, int h) {
        g.blitNineSliced(INVENTORY, x, y, w, h,
                1, SLOT, SLOT, 7, 83);
    }

    /**
     * The light vanilla puts over the slot
     * under the mouse.
     */
    public static void highlight(GuiGraphics g,
                                 int x, int y,
                                 int w, int h) {
        g.fill(RenderType.guiOverlay(), x, y,
                x + w, y + h, HIGHLIGHT);
    }

    /**
     * The black box vanilla shows the player
     * in.
     */
    public static void portrait(GuiGraphics g,
                                int x, int y,
                                int w, int h) {
        g.blitNineSliced(INVENTORY, x, y, w, h,
                1, 51, 72, 25, 7);
    }

    /**
     * The page of the recipe book, without
     * its search field.
     */
    public static void book(GuiGraphics g,
                            int x, int y) {
        g.blit(BOOK, x, y, 1, 1, BOOK_WIDTH,
                BOOK_HEIGHT);
    }

    /**
     * A tab on the left edge of the book.
     */
    public static void tab(GuiGraphics g, int x,
                           int y,
                           boolean selected) {
        g.blit(BOOK, x, y, selected ? 188 : 153,
                2, TAB_WIDTH, TAB_HEIGHT);
    }

    public static void scrollBar(GuiGraphics g,
                                 int x, int y,
                                 int h,
                                 float position) {
        g.blitNineSliced(SCROLL_TRACK, x, y,
                SCROLL_WIDTH, h, 1,
                SCROLL_WIDTH, 112, 174, 17);
        int thumbY = y + 1 + Math.round(
                (h - 2 - THUMB_HEIGHT) *
                        position);
        g.blit(CREATIVE_TABS, x + 1, thumbY,
                232, 0, THUMB_WIDTH,
                THUMB_HEIGHT);
    }
}
