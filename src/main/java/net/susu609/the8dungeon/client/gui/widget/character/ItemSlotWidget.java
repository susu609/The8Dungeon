package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * A bare vanilla 18x18 inventory slot.
 * Name, price and hints live in the
 * tooltip, like a real container slot.
 */
public final class ItemSlotWidget extends CharacterChoiceWidget {
    /**
     * Vanilla slot pitch (inventory.png).
     */
    public static final int SIZE = 18;
    private ItemStack stack = ItemStack.EMPTY;

    public ItemSlotWidget(Font font, int x,
                          int y,
                          Runnable action) {
        super(font, x, y, SIZE, SIZE, action);
    }

    public void setStack(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX(), y = getY();
        CharacterTheme.recessed(g, x, y, SIZE,
                SIZE, CharacterTheme.SLOT);
        g.renderItem(stack, x + 1, y + 1);
        g.renderItemDecorations(font, stack,
                x + 1, y + 1);
        // Overlays sit above the item (z 300),
        // as in AbstractContainerScreen.
        if (!active && !selected) {
            g.fill(x + 1, y + 1, x + 17,
                    y + 17, 300,
                    CharacterTheme.DISABLED_OVERLAY);
        } else if (isHoveredOrFocused()) {
            g.fill(x + 1, y + 1, x + 17,
                    y + 17, 300,
                    CharacterTheme.SLOT_HOVER_OVERLAY);
        }
        if (selected) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            CharacterTheme.check(g, x + 10,
                    y + 1);
            g.pose().popPose();
        }
    }
}
