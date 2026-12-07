package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * One-line trait row, button height: polarity
 * tag, name and CP. Effect and lock reason
 * are shown in the tooltip only.
 */
public final class TraitWidget extends CharacterChoiceWidget {
    /**
     * Same height as a vanilla Button.
     */
    public static final int HEIGHT = 20;
    private boolean positive;

    public TraitWidget(Font font, int x, int y,
                       int width,
                       Runnable action) {
        super(font, x, y, width,
                HEIGHT, action);
    }

    public void setPositive(boolean positive) {
        this.positive = positive;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawFrame(g);
        boolean live = active || selected;
        int x = getX(), y = getY() + 6, w =
                getWidth();
        int left = x + 5;
        // Keep room for the check mark.
        int right = x + w - (selected ? 13 : 5);
        int accent =
                !live ? CharacterTheme.DISABLED
                        : positive ?
                        CharacterTheme.GREEN_DARK :
                        CharacterTheme.RED_DARK;
        String tag = positive ? "+" : "-";
        text(g, tag, left, y, accent);
        int priceWidth = font.width(price);
        int nameX = left + font.width(tag) + 3;
        text(g, fit(label,
                        right - nameX - priceWidth - 4),
                nameX, y, textColor());
        text(g, price, right - priceWidth, y,
                priceColor());
    }
}
