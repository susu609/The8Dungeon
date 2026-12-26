package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Central palette and pixel-art primitives
 * for the character creation screen.
 * Colors follow the vanilla 1.20.1 container
 * textures (inventory.png, generic_54.png):
 * raised panels are lit from the top-left,
 * recessed slots from the bottom-right.
 * Everything is drawn with fills so bevels
 * stay one GUI pixel wide at every size.
 */
public final class CharacterTheme {
    // Vanilla container colors.
    public static final int PANEL = 0xFFC6C6C6;
    public static final int HIGHLIGHT =
            0xFFFFFFFF;
    public static final int SHADOW = 0xFF555555;
    public static final int BORDER = 0xFF000000;
    public static final int SLOT = 0xFF8B8B8B;
    public static final int SLOT_SHADOW =
            0xFF373737;
    public static final int PREVIEW =
            0xFF373737;
    public static final int TAB_INACTIVE =
            0xFFA0A0A0;

    // Text on light panels (vanilla
    // container labels use 0x404040).
    public static final int TEXT = 0xFF404040;
    public static final int TEXT_MUTED =
            0xFF606060;
    public static final int DISABLED =
            0xFF808080;
    public static final int GREEN_DARK =
            0xFF1E7A1E;
    public static final int RED_DARK =
            0xFFA82020;
    public static final int GOLD_DARK =
            0xFF8C5A00;

    // Accents for the dark (dimmed world /
    // preview) background: vanilla chat colors.
    public static final int TEXT_LIGHT =
            0xFFFFFFFF;
    public static final int TEXT_LIGHT_MUTED =
            0xFFA8A8A8;
    public static final int GREEN = 0xFF55FF55;
    public static final int RED = 0xFFFF5555;
    public static final int GOLD = 0xFFFFAA00;
    public static final int HOVER = 0xFFFFFFA0;

    /**
     * Vanilla slot hover overlay
     * (AbstractContainerScreen
     * .renderSlotHighlight).
     */
    public static final int SLOT_HOVER_OVERLAY =
            0x80FFFFFF;
    public static final int DISABLED_OVERLAY =
            0x90C6C6C6;

    private CharacterTheme() {
    }

    /** Large container panel: black outline
     * with cut corners and a two-pixel bevel
     * . */
    public static void panel(GuiGraphics g, int x, int y, int w,
                             int h) {
        if (w < 8 || h < 8) return;
        int r = x + w, b = y + h;
        g.fill(x + 2, y, r - 2, y + 1, BORDER);
        g.fill(x + 2, b - 1, r - 2, b, BORDER);
        g.fill(x, y + 2, x + 1, b - 2, BORDER);
        g.fill(r - 1, y + 2, r, b - 2, BORDER);
        g.fill(x + 1, y + 1, x + 2, y + 2,
                BORDER);
        g.fill(r - 2, y + 1, r - 1, y + 2,
                BORDER);
        g.fill(x + 1, b - 2, x + 2, b - 1,
                BORDER);
        g.fill(r - 2, b - 2, r - 1, b - 1,
                BORDER);
        g.fill(x + 1, y + 2, r - 1, b - 2,
                PANEL);
        g.fill(x + 2, y + 1, r - 2, b - 1,
                PANEL);
        g.fill(x + 2, y + 2, r - 3, y + 3,
                HIGHLIGHT);
        g.fill(x + 2, y + 2, x + 3, b - 3,
                HIGHLIGHT);
        g.fill(x + 3, y + 3, x + 4, y + 4,
                HIGHLIGHT);
        g.fill(x + 3, b - 3, r - 2, b - 2,
                SHADOW);
        g.fill(r - 3, y + 3, r - 2, b - 2,
                SHADOW);
        g.fill(r - 4, b - 4, r - 3, b - 3,
                SHADOW);
    }

    /**
     * Small raised element (card, tab) with
     * a one-pixel bevel.
     */
    public static void raised(GuiGraphics g,
                              int x, int y,
                              int w, int h,
                              int fill) {
        if (w < 2 || h < 2) return;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1,
                HIGHLIGHT);
        g.fill(x, y, x + 1, y + h - 1,
                HIGHLIGHT);
        g.fill(x + 1, y + h - 1, x + w, y + h,
                SHADOW);
        g.fill(x + w - 1, y + 1, x + w, y + h,
                SHADOW);
    }

    /**
     * Vanilla inventory slot: dark top-left,
     * white bottom-right.
     */
    public static void recessed(GuiGraphics g,
                                int x, int y,
                                int w, int h,
                                int fill) {
        if (w < 2 || h < 2) return;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1,
                SLOT_SHADOW);
        g.fill(x, y, x + 1, y + h - 1,
                SLOT_SHADOW);
        g.fill(x + 1, y + h - 1, x + w, y + h,
                HIGHLIGHT);
        g.fill(x + w - 1, y + 1, x + w, y + h,
                HIGHLIGHT);
    }

    /**
     * One-pixel outline drawn just inside
     * the given bounds.
     */
    public static void outline(GuiGraphics g,
                               int x, int y,
                               int w, int h,
                               int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h,
                color);
        g.fill(x, y + 1, x + 1, y + h - 1,
                color);
        g.fill(x + w - 1, y + 1, x + w,
                y + h - 1, color);
    }

    /**
     * Selection: black outer line and a
     * green inner line, like a highlighted
     * slot.
     */
    public static void selection(GuiGraphics g,
                                 int x, int y,
                                 int w, int h) {
        outline(g, x, y, w, h, BORDER);
        outline(g, x + 1, y + 1, w - 2, h - 2,
                GREEN_DARK);
    }

    /**
     * 7x5 pixel check mark with a black
     * shadow, top-left at (x, y).
     */
    public static void check(GuiGraphics g,
                             int x, int y) {
        int[][] px =
                {{0, 2}, {1, 3}, {2, 4}, {3, 3},
                        {4, 2}, {5, 1}, {6, 0}};
        for (int[] p : px)
            g.fill(x + p[0] + 1, y + p[1] + 1,
                    x + p[0] + 2, y + p[1] + 2,
                    BORDER);
        for (int[] p : px)
            g.fill(x + p[0], y + p[1],
                    x + p[0] + 1, y + p[1] + 1,
                    GREEN);
    }

    /**
     * Engraved horizontal separator.
     */
    public static void separator(GuiGraphics g,
                                 int x, int y,
                                 int w) {
        g.fill(x, y, x + w, y + 1, SHADOW);
        g.fill(x, y + 1, x + w, y + 2,
                HIGHLIGHT);
    }

    public static int mix(int from, int to, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round(((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /**
     * Text cut to maxWidth, ending in "...".
     */
    public static String fit(Font font,
                             String text,
                             int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth)
            return text;
        if (maxWidth < font.width("..."))
            return "";
        return font.plainSubstrByWidth(text,
                maxWidth - font.width("...")) +
                "...";
    }

    /**
     * Tooltip wrapped to fit the screen.
     */
    public static void tooltip(
            GuiGraphics g, Font font,
            List<Component> text, int mx,
            int my) {
        int w = Math.max(60, Math.min(220,
                g.guiWidth() - 24));
        List<FormattedCharSequence> lines =
                new ArrayList<>();
        for (Component line : text)
            lines.addAll(font.split(line, w));
        g.renderTooltip(font, lines, mx, my);
    }
}
