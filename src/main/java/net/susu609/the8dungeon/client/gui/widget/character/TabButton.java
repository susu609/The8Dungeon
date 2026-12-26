package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Container-style tab: the current tab
 * shares the panel face and covers its
 * top edge,
 * other tabs are darker and sit behind
 * it. Still a focusable, narrated button.
 */
public final class TabButton
        extends AbstractButton {
    private final Font font;
    private final Runnable action;
    private boolean current;

    public TabButton(Font font, int x,
                     int y, int w, int h,
                     Component label,
                     Runnable action) {
        super(x, y, w, h, label);
        this.font = font;
        this.action = action;
    }

    public void setCurrent(boolean current) {
        this.current = current;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void updateWidgetNarration(
            @NotNull NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    @Override
    protected void renderWidget(
            @NotNull GuiGraphics g,
            int mouseX, int mouseY,
            float partialTick) {
        int x = getX(), y = getY(), w =
                getWidth(), h = getHeight();
        int r = x + w;
        if (current) {
            // Extends 3px down over the
            // panel border and highlight
            // so both merge.
            int b = y + h + 3;
            g.fill(x + 1, y, r - 1, y + 1,
                    CharacterTheme.BORDER);
            g.fill(x, y + 1, x + 1, b - 3,
                    CharacterTheme.BORDER);
            g.fill(r - 1, y + 1, r, b - 3,
                    CharacterTheme.BORDER);
            g.fill(x + 1, y + 1, r - 1, b,
                    CharacterTheme.PANEL);
            g.fill(x + 1, y + 1, r - 2,
                    y + 2,
                    CharacterTheme.HIGHLIGHT);
            g.fill(x + 1, y + 1, x + 2, b,
                    CharacterTheme.HIGHLIGHT);
            g.fill(r - 2, y + 2, r - 1,
                    b - 1,
                    CharacterTheme.SHADOW);
        } else {
            int b = y + h;
            g.fill(x + 1, y + 2, r - 1,
                    y + 3,
                    CharacterTheme.BORDER);
            g.fill(x, y + 3, x + 1, b,
                    CharacterTheme.BORDER);
            g.fill(r - 1, y + 3, r, b,
                    CharacterTheme.BORDER);
            int face =
                    isHoveredOrFocused() ?
                            0xFFB4B4B4 :
                            CharacterTheme.TAB_INACTIVE;
            g.fill(x + 1, y + 3, r - 1, b,
                    face);
            g.fill(x + 1, y + 3, r - 2,
                    y + 4, 0xFFD8D8D8);
            g.fill(x + 1, y + 3, x + 2, b,
                    0xFFD8D8D8);
            g.fill(r - 2, y + 4, r - 1, b,
                    CharacterTheme.SHADOW);
        }
        String text =
                getMessage().getString();
        if (font.width(text) > w - 4)
            text = font.plainSubstrByWidth(
                    text,
                    Math.max(0, w - 4));
        int ty = y + (current ? 6 : 7);
        g.drawString(font, text, x +
                        (w - font.width(text)) / 2,
                ty,
                current ?
                        CharacterTheme.TEXT :
                        CharacterTheme.TEXT_MUTED,
                false);
        if (isFocused())
            CharacterTheme.outline(g, x - 1,
                    y - 1, w + 2, h + 2,
                    CharacterTheme.HIGHLIGHT);
    }
}
