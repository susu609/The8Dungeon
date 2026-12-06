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

    /**
     * Vanilla-style card. Hover brightens
     * the face, selection adds a framed
     * border and a
     * check mark, disabled cards are
     * flattened. Returns the eased hover
     * amount (0..1).
     */
    protected float drawFrame(GuiGraphics g) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        float target = active && isHoveredOrFocused() ? 1 : 0;
        hoverBlend += (target - hoverBlend) * Math.min(1f, elapsed * 15f);
        if (!active && !selected) {
            g.fill(x, y, x + w, y + h,
                    0xFFB0B0B0);
            CharacterTheme.outline(g, x, y, w,
                    h, CharacterTheme.DISABLED);
        } else {
            CharacterTheme.raised(g, x, y, w, h,
                    CharacterTheme.mix(
                            CharacterTheme.PANEL,
                            0xFFDADADA,
                            hoverBlend));
        }
        if (selected) {
            CharacterTheme.selection(g, x, y, w,
                    h);
            CharacterTheme.check(g, x + w - 10,
                    y + 3);
        } else if (hoverBlend > 0.05f) {
            CharacterTheme.outline(g, x, y, w,
                    h,
                    CharacterTheme.mix(
                            CharacterTheme.SHADOW,
                            CharacterTheme.HOVER,
                            hoverBlend));
        }
        // Keyboard focus keeps the vanilla
        // white focus outline.
        if (isFocused())
            CharacterTheme.outline(g, x - 1,
                    y - 1, w + 2, h + 2,
                    CharacterTheme.HIGHLIGHT);
        return hoverBlend;
    }

    protected void text(GuiGraphics g,
                        String text, int x,
                        int y, int color) {
        g.drawString(font, text, x, y, color,
                false);
    }

    protected String fit(String text, int width) {
        if (width <= 0) return "";
        if (font.width(text) <= width) return text;
        int dots = font.width("...");
        return width < dots ? "" : font.plainSubstrByWidth(text, width - dots) + "...";
    }

    protected int textColor() {
        return active || selected ?
                CharacterTheme.TEXT :
                CharacterTheme.DISABLED;
    }

    protected int priceColor() {
        // Refunds/bonuses read as gains,
        // spending as gold cost.
        if (!active && !selected)
            return CharacterTheme.DISABLED;
        return price.startsWith("+") ?
                CharacterTheme.GREEN_DARK :
                CharacterTheme.GOLD_DARK;
    }

}
