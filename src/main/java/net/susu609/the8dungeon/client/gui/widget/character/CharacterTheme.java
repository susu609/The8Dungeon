package net.susu609.the8dungeon.client.gui.widget.character;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Pixel-art panel texture with fixed one-pixel bevels at every GUI scale.
 */
public final class CharacterTheme {
    private static final ResourceLocation PANEL =
            ResourceLocation.fromNamespaceAndPath(Susu609Mod.MODID,
                    "textures/gui/character/panel.png");

    private CharacterTheme() {
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        if (w < 4 || h < 4) return;
        g.fill(x, y, x + w, y + h, 0xFF786448);
        g.blit(PANEL, x + 1, y + 1, w - 2, h - 2, 0f, 0f, 64, 64, 64, 64);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF958060);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF18140F);
    }

    public static int mix(int from, int to, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round(((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
