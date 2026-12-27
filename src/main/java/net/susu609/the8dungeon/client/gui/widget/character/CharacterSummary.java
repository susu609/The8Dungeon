package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.character.CharacterTrait;
import net.susu609.the8dungeon.character.StarterItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Left panel of the character screen: player
 * preview, then a scrolled list of the chosen
 * class, stats, items and traits.
 */
public final class CharacterSummary {
    private static final String KEY =
            "screen.susu609.character.";
    /**
     * Inner padding of the container panel.
     */
    private static final int PAD = 6;
    private static final int PREVIEW_MIN = 46,
            PREVIEW_MAX = 96;
    private static final int SLOT =
            ItemSlotWidget.SIZE;
    private static final String[] STATS = {
            "STR", "DEX", "CON", "INT",
            "SPD", "CHA", "LCK"};
    private static final int BASE_STAT = 5;
    /**
     * One 16x16 icon per entry of STATS, slot
     * gray with a dark outline.
     */
    private static final ResourceLocation
            STAT_ICONS = ResourceLocation
            .fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "textures/gui/character" +
                            "/stats.png");
    private static final int STAT_ICON = 16;
    /**
     * Narrowest cell that keeps stat names
     * apart; below it the stats wrap to two rows.
     */
    private static final int STAT_MIN_WIDTH = 21,
            STAT_HEIGHT = 41;

    private final Font font;
    private final CharacterCreation creation;
    private final List<Hover> hovers =
            new ArrayList<>();
    private CharacterPreview preview;
    private int x, top, width, bottom;
    private int scroll, maxScroll, viewTop,
            viewBottom;

    public CharacterSummary(
            Font font,
            CharacterCreation creation) {
        this.font = font;
        this.creation = creation;
    }

    private static Component tr(String key,
                                Object... args) {
        return Component.translatable(KEY + key,
                args);
    }

    // ---- input ----------------------------

    /**
     * Called on init and resize; the scroll
     * position is kept.
     */
    public void layout(Minecraft minecraft,
                       int x, int top,
                       int width,
                       int bottom) {
        preview =
                new CharacterPreview(minecraft);
        this.x = x;
        this.top = top;
        this.width = width;
        this.bottom = bottom;
    }

    public boolean mouseScrolled(double mouseX,
                                 double mouseY,
                                 double delta) {
        if (maxScroll <= 0 || delta == 0 ||
                mouseX < x ||
                mouseX >= x + width ||
                mouseY < viewTop ||
                mouseY >= viewBottom)
            return false;
        scroll = Math.max(0, Math.min(maxScroll,
                scroll - (int) Math.signum(
                        delta) *
                        10));
        return true;
    }

    // ---- drawing --------------------------

    /**
     * True when a tooltip was drawn.
     */
    public boolean renderHover(GuiGraphics g,
                               int mx, int my) {
        for (Hover h : hovers) {
            if (!h.contains(mx, my)) continue;
            if (!h.item().isEmpty())
                g.renderTooltip(font, h.item(),
                        mx, my);
            else CharacterTheme.tooltip(g, font,
                    List.of(h.text()), mx, my);
            return true;
        }
        return false;
    }

    public void render(GuiGraphics g,
                       int mouseX,
                       int mouseY) {
        hovers.clear();
        CharacterTheme.panel(g, x, top, width,
                bottom - top);
        int left = x + PAD + 1;
        int w = width - 2 * PAD - 2;
        viewTop =
                renderHeader(g, left, w, mouseX,
                        mouseY);
        viewBottom = bottom - PAD;
        int textWidth =
                maxScroll > 0 ? w - 6 : w;
        g.enableScissor(left, viewTop, left + w,
                viewBottom);
        int y = viewTop - scroll;
        text(g, creation.getSelectedClass()
                        .displayName(), left, y,
                textWidth, CharacterTheme.TEXT);
        y = renderStats(g, left, y + 11,
                textWidth);
        CharacterTheme.separator(g, left, y - 2,
                textWidth);
        y = renderItems(g, left, y + 2,
                textWidth);
        y = renderTraits(g, left, y, textWidth);
        g.disableScissor();
        // Content height is known only after
        // drawing; the clamp applies from the
        // next frame.
        int content = y + scroll - viewTop;
        int view = Math.max(1,
                viewBottom - viewTop);
        maxScroll = Math.max(0, content - view);
        scroll = Math.max(0,
                Math.min(scroll, maxScroll));
        if (maxScroll > 0)
            renderScrollbar(g, left + w - 4,
                    view,
                    content);
    }

    /**
     * Title and preview; returns the y below.
     * The preview is dropped first when height
     * is short.
     */
    private int renderHeader(GuiGraphics g,
                             int left, int w,
                             int mouseX,
                             int mouseY) {
        int y = top + PAD;
        g.drawString(font,
                fit(tr("summary"), w),
                left, y, CharacterTheme.TEXT,
                false);
        y += 11;
        int h = Math.min(PREVIEW_MAX,
                (bottom - y) / 3);
        if (preview == null || h < PREVIEW_MIN)
            return y;
        CharacterTheme.recessed(g, left, y, w,
                h,
                CharacterTheme.PREVIEW);
        preview.render(g, left + 1, y + 1,
                w - 2,
                h - 2, mouseX, mouseY);
        return y + h + 4;
    }

    /**
     * Framed grid of icon, name and value;
     * returns the y below.
     */
    private int renderStats(GuiGraphics g,
                            int x,
                            int y, int w) {
        int[] values = {
                stat(CharacterTrait.STRONG,
                        CharacterTrait.WEAK),
                BASE_STAT,
                stat(CharacterTrait.HEALTHY,
                        CharacterTrait.FRAIL),
                BASE_STAT,
                stat(CharacterTrait.QUICK,
                        CharacterTrait.SLOW),
                BASE_STAT,
                stat(CharacterTrait.LUCKY,
                        CharacterTrait.UNLUCKY)};
        int columns = (w - 2) / STATS.length >=
                STAT_MIN_WIDTH ?
                STATS.length :
                (STATS.length + 1) / 2;
        int rows = (STATS.length + columns - 1) /
                columns;
        int cell = (w - 2) / columns;
        int left = x + (w - cell * columns) / 2;
        int height = rows * STAT_HEIGHT + 5;
        CharacterTheme.outline(g, x, y, w,
                height, CharacterTheme.SLOT_SHADOW);
        for (int i = 0; i < STATS.length; i++)
            renderStat(g, i, values[i],
                    left + (i % columns) * cell,
                    y + 3 + (i / columns) *
                            STAT_HEIGHT, cell);
        return y + height + 5;
    }

    private int stat(CharacterTrait positive,
                     CharacterTrait negative) {
        return BASE_STAT +
                (creation.hasTrait(positive) ?
                        1 : 0) -
                (creation.hasTrait(negative) ?
                        1 : 0);
    }

    private void renderStat(GuiGraphics g,
                            int index,
                            int value,
                            int x, int y,
                            int cell) {
        int delta = value - BASE_STAT;
        int color = delta > 0 ?
                CharacterTheme.GREEN_DARK :
                delta < 0 ?
                        CharacterTheme.RED_DARK :
                        CharacterTheme.TEXT;
        g.blit(STAT_ICONS,
                x + (cell - STAT_ICON) / 2, y,
                index * STAT_ICON, 0,
                STAT_ICON, STAT_ICON,
                STATS.length * STAT_ICON,
                STAT_ICON);
        centered(g, STATS[index], x, y + 18,
                cell, CharacterTheme.TEXT_MUTED);
        centered(g, String.valueOf(value), x,
                y + 29, cell, color);
        if (y >= viewTop &&
                y + STAT_HEIGHT <= viewBottom)
            hovers.add(new Hover(x, y, cell,
                    STAT_HEIGHT, tr("stat." +
                            STATS[index].toLowerCase(
                                    Locale.ROOT),
                    BASE_STAT, value,
                    delta > 0 ? "+" + delta :
                            String.valueOf(
                                    delta)),
                    ItemStack.EMPTY));
    }

    /**
     * Centers the visible glyphs, without the
     * 1px gap that ends every character.
     */
    private void centered(GuiGraphics g,
                          String text, int x,
                          int y, int cell,
                          int color) {
        g.drawString(font, text, x +
                        (cell - font.width(text) +
                                1) / 2,
                y, color, false);
    }

    private int renderItems(GuiGraphics g,
                            int x,
                            int y, int w) {
        text(g, tr("items_summary",
                        creation.getSelectedItems()
                                .size()), x,
                y, w,
                CharacterTheme.TEXT);
        y += 11;
        int perRow = Math.max(1, w / SLOT);
        int index = 0;
        for (StarterItem item :
                StarterItem.values()) {
            if (!creation.hasItem(item))
                continue;
            renderItem(g, item.createStack(),
                    x + (index % perRow) * SLOT,
                    y + (index / perRow) *
                            SLOT);
            index++;
        }
        if (index > 0)
            return y + ((index + perRow - 1) /
                    perRow) * SLOT + 3;
        text(g, tr("none"), x, y, w,
                CharacterTheme.TEXT_MUTED);
        return y + 12;
    }

    private void renderItem(GuiGraphics g,
                            ItemStack stack,
                            int x,
                            int y) {
        if (y + SLOT <= viewTop ||
                y >= viewBottom)
            return;
        CharacterTheme.recessed(g, x, y, SLOT,
                SLOT,
                CharacterTheme.SLOT);
        g.renderItem(stack, x + 1, y + 1);
        g.renderItemDecorations(font, stack,
                x + 1,
                y + 1);
        if (y >= viewTop &&
                y + SLOT <= viewBottom)
            hovers.add(
                    new Hover(x, y, SLOT, SLOT,
                            stack.getHoverName(),
                            stack));
    }

    private int renderTraits(GuiGraphics g,
                             int x,
                             int y, int w) {
        text(g, tr("traits_summary",
                        creation.getPositiveTraitCount(),
                        creation.getNegativeTraitCount()),
                x, y, w, CharacterTheme.TEXT);
        y += 11;
        if (creation.getSelectedTraits()
                .isEmpty()) {
            text(g, tr("none"), x, y, w,
                    CharacterTheme.TEXT_MUTED);
            return y + 10;
        }
        for (CharacterTrait trait :
                CharacterTrait.values()) {
            if (!creation.hasTrait(trait))
                continue;
            boolean good = trait.isPositive();
            text(g, Component.literal(
                                    good ? "+ " : "- ")
                            .append(trait.displayName()),
                    x, y, w, good ?
                            CharacterTheme.GREEN_DARK :
                            CharacterTheme.RED_DARK);
            y += 10;
        }
        return y;
    }

    private void renderScrollbar(GuiGraphics g,
                                 int x,
                                 int view,
                                 int content) {
        CharacterTheme.recessed(g, x, viewTop,
                4,
                view, CharacterTheme.SLOT);
        int thumb = Math.max(8,
                view * view / content);
        int y = viewTop +
                (view - thumb) * scroll /
                        maxScroll;
        CharacterTheme.raised(g, x, y, 4, thumb,
                CharacterTheme.PANEL);
    }

    /**
     * One line inside the scrolled view; its
     * tooltip works only where fully visible.
     */
    private void text(GuiGraphics g,
                      Component text, int x,
                      int y,
                      int w, int color) {
        if (y + 9 <= viewTop || y >= viewBottom)
            return;
        g.drawString(font, fit(text, w), x, y,
                color, false);
        if (y >= viewTop && y + 9 <= viewBottom)
            hovers.add(
                    new Hover(x, y, w, 10, text,
                            ItemStack.EMPTY));
    }

    private String fit(Component text, int w) {
        return CharacterTheme.fit(font,
                text.getString(), w);
    }

    private record Hover(int x, int y, int w,
                         int h, Component text,
                         ItemStack item) {
        boolean contains(int mx, int my) {
            return mx >= x && my >= y &&
                    mx < x + w && my < y + h;
        }
    }
}
