package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Clickable equipment tile using the actual vanilla item renderer.
 */
public final class ItemSlotWidget extends CharacterChoiceWidget {
    private ItemStack stack = ItemStack.EMPTY;

    public ItemSlotWidget(Font font, int x, int y, int width, int height, Runnable action) {
        super(font, x, y, width, height, action);
    }

    public void setStack(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawFrame(g, GOLD);
        int x = getX(), y = getY(), w = getWidth(), center = x + w / 2;
        g.fill(center - 10, y + 3, center + 10, y + 23, 0xFF1B1916);
        g.renderItem(stack, center - 8, y + 5);
        g.renderItemDecorations(font, stack, center - 8, y + 5);
        g.drawString(font, selected ? "x" : active ? "+" : "!", x + 4, y + 4,
                selected ? GREEN : active ? MUTED : RED);
        g.drawCenteredString(font, fit(label, w - 6), center, y + 25, textColor());
        g.drawCenteredString(font, fit(price, w - 6), center, y + 36, priceColor());
    }
}
