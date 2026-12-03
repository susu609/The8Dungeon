package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Trait card: title, effect, CP and selection/lock state have separate visual roles.
 */
public final class TraitWidget extends CharacterChoiceWidget {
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
        int accent = positive ? GREEN : RED;
        drawFrame(g, accent);
        int x = getX(), y = getY(), w = getWidth();
        int right = x + w - 5, left = x + 6;
        String prefix = mark() + " ";
        int priceWidth = font.width(price);
        g.drawString(font, fit(prefix + label, w - 15 - priceWidth), left, y + 4, textColor());
        g.drawString(font, price, right - priceWidth, y + 4, priceColor());
        g.drawString(font, fit(effect, w - 12), left, y + 15, active || selected ? accent : MUTED);
        g.drawString(font, fit(status, w - 12), left, y + 25,
                selected ? GREEN : active ? MUTED : RED);
    }
}
