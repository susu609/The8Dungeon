package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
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
    /**
     * Stat bars need this much room.
     */
    private static final int BARS_MIN_WIDTH =
            134,
            BARS_MIN_BOTTOM = 228;
    private static final int SLOT =
            ItemSlotWidget.SIZE;
    private static final String[] STATS = {
            "STR", "DEX", "CON", "INT",
            "SPD", "CHA", "LCK", "HP"};
    private static final int HP = 7;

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

    /**
     * Seven segments are a preview scale, not
     * the attribute cap. Dark gray = filled,
     * green = above base, red = missing base.
     */
    private static void renderBar(
            GuiGraphics g, int x, int y,
            int cell,
            int units) {
        int segment =
                Math.max(2, (cell - 9) / 7);
        for (int i = 0; i < 7; i++) {
            int shade = i < units ?
                    (i >= 5 ?
                            CharacterTheme.GREEN_DARK :
                            CharacterTheme.SHADOW) :
                    i < 5 ?
                            CharacterTheme.RED_DARK :
                            CharacterTheme.SLOT;
            int sx = x + i * (segment + 1);
            g.fill(sx, y, sx + segment, y + 2,
                    shade);
        }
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

    private int renderStats(GuiGraphics g,
                            int x,
                            int y, int w) {
        int con = stat(CharacterTrait.HEALTHY,
                CharacterTrait.FRAIL);
        int[] values = {
                stat(CharacterTrait.STRONG,
                        CharacterTrait.WEAK),
                5, con, 5,
                stat(CharacterTrait.QUICK,
                        CharacterTrait.SLOW),
                5,
                stat(CharacterTrait.LUCKY,
                        CharacterTrait.UNLUCKY),
                con * 4};
        int cell = w / 2;
        boolean bars = w >= BARS_MIN_WIDTH &&
                bottom >= BARS_MIN_BOTTOM;
        int line = bars ? 14 : 10;
        for (int i = 0; i < STATS.length; i++)
            renderStat(g, i, values[i],
                    x + (i % 2) * cell,
                    y + (i / 2) * line,
                    cell, line, bars);
        return y + 4 * line + 3;
    }

    private int stat(CharacterTrait positive,
                     CharacterTrait negative) {
        return 5 +
                (creation.hasTrait(positive) ?
                        1 : 0) -
                (creation.hasTrait(negative) ?
                        1 : 0);
    }

    private void renderStat(GuiGraphics g,
                            int index,
                            int value,
                            int x, int y,
                            int cell,
                            int line,
                            boolean bars) {
        int base = index == HP ? 20 : 5;
        int delta = value - base;
        int color = delta > 0 ?
                CharacterTheme.GREEN_DARK :
                delta < 0 ?
                        CharacterTheme.RED_DARK :
                        CharacterTheme.TEXT;
        String change = delta == 0 ? "" :
                (delta > 0 ? "+" : "") + delta;
        int changeWidth = change.isEmpty() ? 0 :
                font.width(change) + 2;
        if (y + line > viewTop &&
                y < viewBottom) {
            g.drawString(font,
                    CharacterTheme.fit(
                            font,
                            STATS[index] + " " +
                                    value,
                            cell - changeWidth -
                                    1),
                    x, y, color, false);
            if (!change.isEmpty())
                g.drawString(font, change,
                        x + cell - changeWidth,
                        y,
                        color, false);
            if (bars)
                renderBar(g, x, y + 10, cell,
                        index == HP ?
                                value / 4 :
                                value);
        }
        if (y >= viewTop && y + 9 <= viewBottom)
            hovers.add(new Hover(x, y, cell - 1,
                    line, tr("stat." +
                            STATS[index].toLowerCase(
                                    Locale.ROOT),
                    base, value,
                    change.isEmpty() ? "0" :
                            change),
                    ItemStack.EMPTY));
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
