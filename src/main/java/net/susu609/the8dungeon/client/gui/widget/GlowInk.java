package net.susu609.the8dungeon.client.gui.widget;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The look of glow ink on a sign, for icons:
 * the icon
 * keeps its color, and the same icon,
 * darker, shows one
 * pixel around it. Textures need no outline
 * of their own.
 */
public final class GlowInk {
    /**
     * How dark vanilla SignRenderer makes
     * the edge of glowing text.
     */
    public static final float EDGE = 0.4f;

    private GlowInk() {
    }

    /**
     * Draws a w x h icon at u, v of a
     * texture with its edge.
     */
    public static void icon(GuiGraphics g,
                            ResourceLocation texture,
                            int x, int y, int u,
                            int v,
                            int w, int h,
                            int textureWidth,
                            int textureHeight) {
        g.setColor(EDGE, EDGE, EDGE, 1);
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                if (dx != 0 || dy != 0)
                    g.blit(texture, x + dx,
                            y + dy, u, v, w, h,
                            textureWidth,
                            textureHeight);
        g.setColor(1, 1, 1, 1);
        g.blit(texture, x, y, u, v, w, h,
                textureWidth, textureHeight);
    }
}
