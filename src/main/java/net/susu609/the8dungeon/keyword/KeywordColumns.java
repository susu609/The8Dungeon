package net.susu609.the8dungeon.keyword;

import java.util.ArrayList;
import java.util.List;

/**
 * Places the keyword boxes next to a
 * tooltip, in pixels: a column at its side,
 * moved up to stay on the
 * screen, then more columns. What still does
 * not fit is left out.
 */
public final class KeywordColumns {
    public static final int GAP = 3;
    /**
     * Smallest distance to the edge of the
     * screen.
     */
    public static final int MARGIN = 4;
    /**
     * Height of the "hold Shift" box, one
     * line of text.
     */
    public static final int HINT_HEIGHT = 16;

    private KeywordColumns() {
    }

    public static Layout place(int screenWidth,
                               int screenHeight,
                               Anchor anchor,
                               int width,
                               List<Integer> heights) {
        int right = (screenWidth - MARGIN -
                anchor.right()) / (width + GAP);
        int left = (anchor.left() - MARGIN) /
                (width + GAP);
        int room = screenHeight - 2 * MARGIN;
        int needed = pack(heights, room,
                Integer.MAX_VALUE).size();
        boolean toRight =
                right >= Math.min(needed, left);
        List<List<Integer>> columns =
                pack(heights, room, Math.max(0,
                        toRight ? right :
                                left));
        int shown = columns.stream()
                .mapToInt(List::size).sum();
        List<Box> boxes = new ArrayList<>();
        Box hint = null;
        for (int i = 0; i < columns.size();
             i++) {
            boolean hinted =
                    shown < heights.size() &&
                            i ==
                                    columns.size() -
                                            1;
            int height =
                    height(columns.get(i)) +
                            (hinted ? GAP +
                                    HINT_HEIGHT :
                                    0);
            int x = toRight ?
                    anchor.right() + GAP +
                            i * (width + GAP) :
                    anchor.left() - (i + 1) *
                            (width + GAP);
            int y = Math.max(MARGIN,
                    Math.min(anchor.top(),
                            screenHeight -
                                    MARGIN -
                                    height));
            for (int box : columns.get(i)) {
                boxes.add(new Box(x, y));
                y += box + GAP;
            }
            if (hinted) hint = new Box(x, y);
        }
        return new Layout(boxes, hint);
    }

    /**
     * Fills columns from top to bottom. The
     * last allowed column keeps room for the
     * hint if boxes are left.
     */
    private static List<List<Integer>> pack(
            List<Integer> heights, int room,
            int maxColumns) {
        List<List<Integer>> columns =
                new ArrayList<>();
        for (int i = 0; i < heights.size();
             i++) {
            boolean last = columns.size() ==
                    maxColumns;
            int reserved = last &&
                    i < heights.size() - 1 ?
                    GAP + HINT_HEIGHT : 0;
            if (columns.isEmpty() ||
                    !fits(columns.get(
                                    columns.size() - 1),
                            heights.get(i),
                            room - reserved)) {
                if (last) return columns;
                columns.add(new ArrayList<>());
            }
            columns.get(columns.size() - 1)
                    .add(heights.get(i));
        }
        return columns;
    }

    private static boolean fits(
            List<Integer> column, int box,
            int room) {
        return height(column) + GAP + box <=
                room;
    }

    private static int height(
            List<Integer> column) {
        return column.stream()
                .mapToInt(Integer::intValue)
                .sum() +
                GAP * (column.size() - 1);
    }

    /**
     * Outer edges of the tooltip the boxes
     * belong to.
     */
    public record Anchor(int left, int right,
                         int top) {
    }

    public record Box(int x, int y) {
    }

    /**
     * boxes: the first ones of the heights.
     * hint: place of the "hold Shift" box,
     * null if nothing is left out.
     */
    public record Layout(List<Box> boxes,
                         Box hint) {
    }
}
