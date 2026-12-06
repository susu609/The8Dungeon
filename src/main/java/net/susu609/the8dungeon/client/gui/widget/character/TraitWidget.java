package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Neutral trait card: name and CP on the
 * first line, effect second, state or lock
 * reason last.
 * Green/red only mark the polarity tag, the
 * effect and refunds, never the whole card.
 */
public final class TraitWidget extends CharacterChoiceWidget {
    public static final int HEIGHT = 36;
    private String effect = "";
    private String status = "";
    private boolean positive;

    public TraitWidget(Font font, int x, int y, int width, int height, Runnable action) {
        super(font, x, y, width, height, action);
    }

    public void setTrait(Component effect, Component status, boolean positive) {
        this.effect = effect.getString();
        this.status = status.getString();
        this.positive = positive;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawFrame(g);
        boolean live = active || selected;
        int x = getX(), y = getY(), w = getWidth();
        int left = x + 5;
        // Reserve room for the check mark on
        // the right when selected.
        int right = x + w - (selected ? 13 : 5);
        int accent = !live ?
                CharacterTheme.DISABLED :
                positive ?
                        CharacterTheme.GREEN_DARK :
                        CharacterTheme.RED_DARK;
        String tag = positive ? "+" : "-";
        text(g, tag, left, y + 4, accent);
        int priceWidth = font.width(price);
        int nameX = left + font.width(tag) + 3;
        text(g, fit(label,
                        right - nameX - priceWidth - 4),
                nameX, y + 4, textColor());
        text(g, price, right - priceWidth,
                y + 4, priceColor());
        text(g, fit(effect, w - 10), left,
                y + 14, accent);
        int statusColor =
                selected ? CharacterTheme.TEXT :
                        active ?
                                CharacterTheme.TEXT_MUTED :
                                CharacterTheme.RED_DARK;
        text(g, fit(status, w - 10), left,
                y + 24, statusColor);
    }
}
