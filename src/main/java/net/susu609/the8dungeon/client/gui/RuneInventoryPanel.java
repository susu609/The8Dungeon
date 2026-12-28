package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.client.gui.widget.inventory.InventoryTheme;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.util.List;

/**
 * The Rune page of the inventory book: the
 * Runes the
 * player owns, in rows on one plain board.
 */
public final class RuneInventoryPanel {
    /**
     * Room for the 18x18 halo and a gap, so
     * that neighbors do not touch.
     */
    public static final int CELL = 20;

    private RuneInventoryPanel() {
    }

    public static int rows(int columns) {
        return Mth.positiveCeilDiv(
                ClientRuneState.runes.size(),
                columns);
    }

    /**
     * Draws the rows from firstRow on and
     * returns the Rune under the mouse, or
     * an empty stack.
     */
    public static ItemStack render(
            GuiGraphics g, int x, int y,
            int columns, int firstRow,
            int rows, int mouseX, int mouseY) {
        List<String> runes =
                ClientRuneState.runes;
        ItemStack hovered = ItemStack.EMPTY;
        int first = firstRow * columns;
        int shown = Math.min(rows * columns,
                runes.size() - first);
        for (int i = 0; i < shown; i++) {
            int left = x + i % columns * CELL;
            int top = y + i / columns * CELL;
            boolean hover = mouseX >= left &&
                    mouseX < left + CELL
                    && mouseY >= top &&
                    mouseY < top + CELL;
            ItemStack rune = RuneItem.of(
                    ModItemsRegistry.RUNE.get(),
                    runes.get(first + i));
            g.renderItem(rune, left + 2,
                    top + 2);
            if (!hover) continue;
            InventoryTheme.highlight(g, left,
                    top, CELL, CELL);
            hovered = rune;
        }
        return hovered;
    }
}
