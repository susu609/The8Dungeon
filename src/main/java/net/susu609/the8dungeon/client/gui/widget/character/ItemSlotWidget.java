package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Equipment card built around a vanilla
 * 18x18 inventory slot and the real item
 * renderer.
 */
public final class ItemSlotWidget extends CharacterChoiceWidget {
    public static final int HEIGHT = 46;
    private ItemStack stack = ItemStack.EMPTY;

    public ItemSlotWidget(Font font, int x, int y, int width, int height, Runnable action) {
        super(font, x, y, width, height, action);
    }

    public void setStack(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float hover = drawFrame(g);
        int x = getX(), y = getY(), w = getWidth(), center = x + w / 2;
        int sx = center - 9, sy = y + 4;
        CharacterTheme.recessed(g, sx, sy, 18,
                18, CharacterTheme.SLOT);
        g.renderItem(stack, sx + 1, sy + 1);
        g.renderItemDecorations(font, stack,
                sx + 1, sy + 1);
        if (!active && !selected) {
            // Muted item, like a locked
            // slot; the tooltip explains why.
            g.fill(sx + 1, sy + 1, sx + 17,
                    sy + 17, 300,
                    CharacterTheme.DISABLED_OVERLAY);
        } else if (hover > 0.5f) {
            g.fill(sx + 1, sy + 1, sx + 17,
                    sy + 17, 300,
                    CharacterTheme.SLOT_HOVER_OVERLAY);
        }
        int labelWidth =
                font.width(fit(label, w - 6));
        text(g, fit(label, w - 6),
                center - labelWidth / 2, y + 25,
                textColor());
        int priceWidth =
                font.width(fit(price, w - 6));
        text(g, fit(price, w - 6),
                center - priceWidth / 2, y + 35,
                priceColor());
    }
}
