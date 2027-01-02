package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.keyword.PanelPlace;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything about an item that can be taken
 * here, as one block: what it costs on top,
 * the item tooltip below it, its keywords on
 * the right.
 */
public final class OfferPanel {
    private static final int ITEM_WIDTH = 150,
            FRAME = 4, GAP = 3;

    private OfferPanel() {
    }

    /**
     * cost: empty if it is free.
     * item: what the block must not cover.
     */
    public static void draw(
            GuiGraphics graphics,
            ItemStack stack,
            List<Component> cost,
            PanelPlace.Item item, float scale) {
        List<Box> boxes = boxes(
                Minecraft.getInstance(), stack,
                cost);
        int width = 0, height = 0;
        for (Box box : boxes) {
            width = Math.max(width,
                    box.x() + box.width());
            height = Math.max(height,
                    box.y() + box.height());
        }
        PanelPlace place = PanelPlace.beside(
                graphics.guiWidth(),
                graphics.guiHeight(), item,
                width, height, scale);
        if (place.scale() <= 0) return;
        graphics.pose().pushPose();
        graphics.pose().translate(place.x(),
                place.y(), 0);
        graphics.pose().scale(place.scale(),
                place.scale(), 1);
        for (Box box : boxes)
            ShopTooltip.drawAt(graphics,
                    Minecraft.getInstance().font,
                    box.lines(),
                    box.x() + FRAME,
                    box.y() + FRAME);
        graphics.pose().popPose();
    }

    private static List<Box> boxes(
            Minecraft mc, ItemStack stack,
            List<Component> cost) {
        Font font = mc.font;
        List<Box> boxes = new ArrayList<>();
        if (!cost.isEmpty()) boxes.add(box(font,
                ShopTooltip.wrap(font, cost,
                        ITEM_WIDTH), 0, 0));
        int costWidth = boxes.isEmpty() ? 0 :
                boxes.get(0).width();
        Box main = box(font, ShopTooltip.wrap(
                        font,
                        ShopTooltip.itemLines(mc,
                                stack),
                        ITEM_WIDTH), 0,
                boxes.isEmpty() ? 0 :
                        boxes.get(0).height() +
                                GAP);
        boxes.add(main);
        int x = Math.max(costWidth,
                main.width()) + GAP;
        int y = main.y();
        for (Keyword keyword :
                KeywordTooltip.keywordsOf(
                        stack)) {
            Box box = box(font,
                    KeywordTooltip.text(font,
                            keyword), x, y);
            boxes.add(box);
            y += box.height() + GAP;
        }
        return boxes;
    }

    private static Box box(Font font,
                           List<FormattedCharSequence> lines,
                           int x, int y) {
        return new Box(lines, x, y,
                ShopTooltip.width(font, lines) +
                        2 * FRAME,
                ShopTooltip.height(lines) +
                        2 * FRAME);
    }

    /**
     * A tooltip; x, y: outer corner.
     */
    private record Box(
            List<FormattedCharSequence> lines,
            int x, int y, int width,
            int height) {
    }
}
