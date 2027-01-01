package net.susu609.the8dungeon.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import net.susu609.the8dungeon.client.gui.widget.inventory.InventoryTheme;
import net.susu609.the8dungeon.client.gui.widget.inventory.StatGrid;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.util.*;

/**
 * The second picture of a replay: all stats
 * and Runes of the player, and the screen
 * they have open.
 */
final class ReplayPlayerView {
    private static final int MARGIN = 4;
    private static final int PAD = 5;
    private static final int STATS_WIDTH = 145;
    private static final int RUNE_CELL = 19;
    private static final int RUNE_COLUMNS =
            (STATS_WIDTH - PAD * 2) / RUNE_CELL;
    private static final int CAPTION = 12;

    private static boolean shown;

    private ReplayPlayerView() {
    }

    static boolean isShown() {
        return shown;
    }

    static void toggle() {
        shown = !shown;
    }

    static void hide() {
        shown = false;
    }

    /**
     * Fills the window; the content stays
     * between top and bottom.
     */
    static void render(GuiGraphics g, int top,
                       int bottom, int mouseX,
                       int mouseY,
                       float partialTick) {
        drawBackground(g);
        Player player =
                ReplayModBridge.recordedPlayer();
        if (player == null) return;
        List<Component> tooltip =
                new ArrayList<>();
        int height = bottom - top;
        CharacterTheme.panel(g, MARGIN, top,
                STATS_WIDTH, height);
        int x = MARGIN + PAD, y = top + PAD;
        InventoryTheme.board(g, x - 2, y - 2,
                STATS_WIDTH - PAD * 2 + 4,
                height - PAD * 2 + 4);
        tooltip.addAll(
                StatGrid.renderAll(g, player, x,
                        y,
                        STATS_WIDTH - PAD * 2,
                        mouseX, mouseY));
        y += StatGrid.ALL_HEIGHT + 2;
        tooltip.addAll(drawRunes(g, x, y,
                (bottom - PAD - y) / RUNE_CELL,
                mouseX, mouseY));
        drawGui(g, player, top, height, mouseX,
                mouseY, partialTick);
        if (!tooltip.isEmpty())
            g.renderTooltip(
                    Minecraft.getInstance().font,
                    tooltip, Optional.empty(),
                    mouseX, mouseY);
    }

    /**
     * The same dirt as behind the list of
     * replays.
     */
    private static void drawBackground(
            GuiGraphics g) {
        g.setColor(0.25F, 0.25F, 0.25F, 1F);
        g.blit(Screen.BACKGROUND_LOCATION, 0, 0,
                0, 0, 0, g.guiWidth(),
                g.guiHeight(), 32, 32);
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static void drawGui(GuiGraphics g,
                                Player player,
                                int top,
                                int height,
                                int mouseX,
                                int mouseY,
                                float partialTick) {
        int x = MARGIN * 2 + STATS_WIDTH;
        int width = g.guiWidth() - MARGIN - x;
        g.drawCenteredString(
                Minecraft.getInstance().font,
                ReplayOpenGui.caption(),
                x + width / 2, top + 1,
                CharacterTheme.TEXT_LIGHT);
        ReplayOpenGui.render(g, player, x,
                top + CAPTION, width,
                height - CAPTION, mouseX,
                mouseY, partialTick);
    }

    /**
     * Equal Runes share a cell. Without room
     * for all, the last cell says how many
     * kinds are left.
     */
    private static List<Component> drawRunes(
            GuiGraphics g, int x, int y,
            int rows, int mouseX, int mouseY) {
        Map<String, Integer> counts =
                new LinkedHashMap<>();
        ClientRuneState.runes.forEach(
                rune -> counts.merge(rune, 1,
                        Integer::sum));
        List<String> runes =
                List.copyOf(counts.keySet());
        int cells = Math.max(0, rows) *
                RUNE_COLUMNS;
        int drawn = runes.size() <= cells ?
                runes.size() :
                Math.max(0, cells - 1);
        List<Component> tooltip = List.of();
        for (int i = 0; i < drawn; i++) {
            int left = x + i % RUNE_COLUMNS *
                    RUNE_CELL, top = y +
                    i / RUNE_COLUMNS *
                            RUNE_CELL;
            ItemStack rune = RuneItem.of(
                    ModItemsRegistry.RUNE.get(),
                    runes.get(i));
            rune.setCount(
                    counts.get(runes.get(i)));
            if (drawRune(g, rune, left, top,
                    mouseX, mouseY))
                tooltip =
                        Screen.getTooltipFromItem(
                                Minecraft.getInstance(),
                                rune);
        }
        if (drawn < runes.size() && cells > 0)
            g.drawString(
                    Minecraft.getInstance().font,
                    "+" + (runes.size() -
                            drawn),
                    x + drawn % RUNE_COLUMNS *
                            RUNE_CELL + 2, y +
                            drawn /
                                    RUNE_COLUMNS *
                                    RUNE_CELL +
                            5,
                    CharacterTheme.TEXT_LIGHT,
                    true);
        return tooltip;
    }

    /**
     * True if the mouse is on it.
     */
    private static boolean drawRune(
            GuiGraphics g, ItemStack rune,
            int x, int y, int mouseX,
            int mouseY) {
        g.renderItem(rune, x + 1, y + 1);
        g.renderItemDecorations(
                Minecraft.getInstance().font,
                rune, x + 1, y + 1);
        boolean hover = mouseX >= x &&
                mouseX < x + RUNE_CELL &&
                mouseY >= y &&
                mouseY < y + RUNE_CELL;
        if (hover)
            InventoryTheme.highlight(g, x, y,
                    RUNE_CELL, RUNE_CELL);
        return hover;
    }
}
