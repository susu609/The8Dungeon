package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * Shared visual state; validation and selection remain in CharacterCreation.
 */
public abstract class CharacterChoiceWidget extends AbstractButton {
    protected static final int WHITE = 0xFFF0E9DC, MUTED = 0xFFB4ADA1;
    protected static final int GREEN = 0xFFA5D692, RED = 0xFFFF998C, GOLD = 0xFFE8C77B;
    protected final Font font;
    private final Runnable action;
    protected boolean selected;
    protected String price = "";
    protected String label = "";
    private float hoverBlend;
    private long lastFrame;

    protected CharacterChoiceWidget(Font font, int x, int y, int width, int height,
                                    Runnable action) {
        super(x, y, width, height, Component.literal(""));
        this.font = font;
        this.action = action;
    }

    public void setChoice(Component name, String price, boolean selected, boolean enabled,
                          Component reason) {
        this.label = name.getString();
        this.price = price;
        this.selected = selected;
        this.active = enabled;
        setMessage(name.copy().append(" " + price + ". ").append(reason));
    }

    @Override
    public void onPress() {
        if (active && visible) action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    protected void drawFrame(GuiGraphics g, int accent) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int border = selected ? GREEN : !active ? 0xFF55514A : 0xFF706656;
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        float target = active && isHoveredOrFocused() ? 1 : 0;
        hoverBlend += (target - hoverBlend) * Math.min(1f, elapsed * 15f);
        border = isFocused() ? GOLD : CharacterTheme.mix(border, GOLD, hoverBlend);
        int bg = selected ? 0xFF303E2D :
                !active ? 0xFF292724 : CharacterTheme.mix(0xFF302C26, 0xFF423B31, hoverBlend);
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        g.fill(x + 1, y + 1, x + 3, y + h - 1, selected ? GREEN : !active ? 0xFF6B6258 : accent);
    }

    protected String fit(String text, int width) {
        if (width <= 0) return "";
        if (font.width(text) <= width) return text;
        int dots = font.width("...");
        return width < dots ? "" : font.plainSubstrByWidth(text, width - dots) + "...";
    }

    protected int textColor() {
        return active || selected ? WHITE : MUTED;
    }

    protected int priceColor() {
        return !active && !selected ? MUTED : price.startsWith("+") ? GREEN : GOLD;
    }

    protected String mark() {
        return selected ? "[x]" : active ? "[ ]" : "[!]"; }
}
