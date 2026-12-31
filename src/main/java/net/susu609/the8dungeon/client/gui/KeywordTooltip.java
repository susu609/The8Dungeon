package net.susu609.the8dungeon.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.keyword.KeywordColumns;
import net.susu609.the8dungeon.keyword.KeywordText;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.util.ArrayList;
import java.util.List;

/**
 * One small tooltip per keyword, next to the
 * tooltip of a Rune or Relic.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class KeywordTooltip {
    /**
     * Widest text of the item tooltip and of
     * a keyword box.
     */
    private static final int ITEM_WIDTH = 150,
            KEYWORD_WIDTH = 130;
    /**
     * Vanilla frame around the text.
     */
    private static final int FRAME = 4;
    /**
     * The boxes are tooltips too; they must
     * not get boxes of their own.
     */
    private static boolean drawing;

    private KeywordTooltip() {
    }

    private static boolean hasKeywords(
            ItemStack stack) {
        return stack.getItem() instanceof RuneItem ||
                stack.getItem() instanceof RelicItem;
    }

    @SubscribeEvent
    public static void onGatherComponents(
            RenderTooltipEvent.GatherComponents event) {
        if (!hasKeywords(event.getItemStack()))
            return;
        event.setMaxWidth(
                event.getMaxWidth() < 0 ?
                        ITEM_WIDTH :
                        Math.min(ITEM_WIDTH,
                                event.getMaxWidth()));
    }

    /**
     * Lowest: other mods may still move the
     * tooltip.
     */
    @SubscribeEvent(
            priority = EventPriority.LOWEST)
    public static void onRenderTooltip(
            RenderTooltipEvent.Pre event) {
        if (drawing || !hasKeywords(
                event.getItemStack())) return;
        List<Keyword> keywords = keywordsOf(
                event.getItemStack());
        if (keywords.isEmpty()) return;
        int width = 0, height =
                event.getComponents().size() ==
                        1 ? -2 : 0;
        for (ClientTooltipComponent line :
                event.getComponents()) {
            width = Math.max(width,
                    line.getWidth(
                            event.getFont()));
            height += line.getHeight();
        }
        Vector2ic place =
                event.getTooltipPositioner()
                        .positionTooltip(
                                event.getScreenWidth(),
                                event.getScreenHeight(),
                                event.getX(),
                                event.getY(),
                                width, height);
        int shift = shiftForColumn(
                event.getScreenWidth(),
                place.x() - FRAME,
                place.x() + width + FRAME);
        event.setX(event.getX() - shift);
        draw(event.getGraphics(),
                event.getFont(), keywords,
                new KeywordColumns.Anchor(
                        place.x() - FRAME -
                                shift,
                        place.x() + width +
                                FRAME - shift,
                        place.y() - FRAME));
    }

    public static List<Keyword> keywordsOf(
            ItemStack stack) {
        return hasKeywords(stack) ?
                KeywordText.keywordsIn(
                        stack.getTooltipLines(
                                Minecraft.getInstance().player,
                                TooltipFlag.NORMAL)) :
                List.of();
    }

    /**
     * How far a tooltip must move left so
     * one column fits at a side; 0 if it
     * fits already or never can.
     */
    static int shiftForColumn(int screenWidth,
                              int left,
                              int right) {
        int column = KEYWORD_WIDTH + 2 * FRAME +
                KeywordColumns.GAP +
                KeywordColumns.MARGIN;
        int missing =
                right + column - screenWidth;
        return missing <= 0 || left >= column ||
                left - missing < 0 ? 0 :
                missing;
    }

    /**
     * Shift shows the keywords that found no
     * room instead of the first ones.
     */
    static void draw(GuiGraphics graphics,
                     Font font,
                     List<Keyword> keywords,
                     KeywordColumns.Anchor anchor) {
        List<List<FormattedCharSequence>>
                boxes = new ArrayList<>();
        for (Keyword keyword : keywords)
            boxes.add(text(font, keyword));
        KeywordColumns.Layout layout =
                place(graphics, font, boxes,
                        anchor);
        int left = boxes.size() -
                layout.boxes().size();
        if (left > 0 && Screen.hasShiftDown()) {
            boxes = boxes.subList(
                    layout.boxes().size(),
                    boxes.size());
            layout =
                    place(graphics, font, boxes,
                            anchor);
            left = boxes.size() -
                    layout.boxes().size();
        }
        drawing = true;
        try {
            for (int i = 0;
                 i < layout.boxes().size(); i++)
                drawBox(graphics, font,
                        boxes.get(i),
                        layout.boxes().get(i));
            if (layout.hint() != null)
                drawBox(graphics, font,
                        List.of(Component.translatable(
                                        "keyword.susu609.more",
                                        left).withStyle(
                                        ChatFormatting.DARK_GRAY)
                                .getVisualOrderText()),
                        layout.hint());
        } finally {
            drawing = false;
        }
    }

    private static List<FormattedCharSequence> text(
            Font font, Keyword keyword) {
        List<FormattedCharSequence> lines =
                new ArrayList<>(font.split(
                        keyword.title(),
                        KEYWORD_WIDTH));
        lines.addAll(font.split(
                keyword.description(),
                KEYWORD_WIDTH));
        return lines;
    }

    private static KeywordColumns.Layout place(
            GuiGraphics graphics, Font font,
            List<List<FormattedCharSequence>> boxes,
            KeywordColumns.Anchor anchor) {
        int width = boxes.stream()
                .flatMap(List::stream)
                .mapToInt(font::width).max()
                .orElse(0) + 2 * FRAME;
        // Vanilla: 10 px per line, 2 more
        // below the first.
        List<Integer> heights = boxes.stream()
                .map(lines ->
                        10 * lines.size() +
                                2 * FRAME)
                .toList();
        return KeywordColumns.place(
                graphics.guiWidth(),
                graphics.guiHeight(), anchor,
                width, heights);
    }

    private static void drawBox(
            GuiGraphics graphics, Font font,
            List<FormattedCharSequence> lines,
            KeywordColumns.Box box) {
        int x = box.x() + FRAME, y =
                box.y() + FRAME;
        graphics.renderTooltip(font, lines,
                (screenWidth, screenHeight,
                 mouseX, mouseY, width,
                 height) ->
                        new Vector2i(x, y), x,
                y);
    }
}
