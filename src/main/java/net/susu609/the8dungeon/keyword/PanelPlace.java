package net.susu609.the8dungeon.keyword;

import net.minecraft.util.Mth;

/**
 * Where a panel of tooltips goes next to the
 * item it describes, in GUI pixels. It never
 * covers the item: it is on the right if it
 * fits there, otherwise on the side with more
 * room, and shrinks to that room.
 */
public record PanelPlace(float x, float y,
                         float scale) {
    /**
     * Distance to the edge of the screen.
     */
    public static final int MARGIN = 4;
    /**
     * Distance to the item.
     */
    private static final int GAP = 6;

    /**
     * width, height: of the panel at scale 1.
     */
    public static PanelPlace beside(
            int screenWidth, int screenHeight,
            Item item, int width, int height,
            float wantedScale) {
        float tall =
                (screenHeight - 2F * MARGIN)
                        / height;
        float wanted =
                Math.min(wantedScale, tall);
        float right = (screenWidth - MARGIN -
                item.right() - GAP) / width;
        float left = (item.left() - GAP -
                MARGIN) / width;
        boolean toRight =
                right >= Math.min(wanted, left);
        float scale = Math.min(wanted,
                toRight ? right : left);
        float x = toRight ? item.right() + GAP :
                item.left() - GAP -
                        width * scale;
        float middle =
                (item.top() + item.bottom()) /
                        2;
        float y = Mth.clamp(
                middle - height * scale / 2,
                MARGIN, screenHeight - MARGIN -
                        height * scale);
        return new PanelPlace(x, y, scale);
    }

    /**
     * Edges of the item on the screen.
     */
    public record Item(float left, float top,
                       float right,
                       float bottom) {
    }
}
