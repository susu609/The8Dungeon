package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Slot showing the 16x16 icon of a class or
 * trait. Items use {@link ItemSlotWidget}.
 */
public final class IconSlotWidget
        extends AbstractButton {
    private static final int SIZE =
            ItemSlotWidget.SIZE;
    private final Runnable action;
    private ResourceLocation texture;
    private boolean selected;

    public IconSlotWidget(int x, int y,
                          Runnable action) {
        super(x, y, SIZE, SIZE,
                Component.empty());
        this.action = action;
    }

    public void setChoice(Component name,
                          ResourceLocation texture,
                          boolean selected) {
        setMessage(name);
        this.texture = texture;
        this.selected = selected;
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
            @NotNull GuiGraphics g, int mouseX,
            int mouseY, float partialTick) {
        int x = getX(), y = getY();
        CharacterTheme.recessed(g, x, y, SIZE,
                SIZE, CharacterTheme.SLOT);
        if (texture != null)
            g.blit(texture, x + 1, y + 1, 0, 0,
                    16, 16, 16, 16);
        if (!active && !selected)
            g.fill(x + 1, y + 1, x + 17, y + 17,
                    CharacterTheme.DISABLED_OVERLAY);
        else if (isHoveredOrFocused())
            g.fill(x + 1, y + 1, x + 17, y + 17,
                    CharacterTheme.SLOT_HOVER_OVERLAY);
        if (selected)
            CharacterTheme.check(g, x + 10,
                    y + 1);
    }
}
