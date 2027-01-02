package net.susu609.the8dungeon.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.susu609.the8dungeon.dungeon.ShopPrices;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.keyword.KeywordColumns;
import net.susu609.the8dungeon.relic.RelicItem;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Two vanilla tooltips side by side: what the item is, and what the shop says about it. */
public final class ShopTooltip {
    private static final int ITEM_WIDTH = 170, SHOP_WIDTH = 110;
    /** Tooltip frame around the text, and distance from the cursor. */
    private static final int FRAME = 4, GAP = 2, CURSOR = 12;

    private ShopTooltip() {
    }

    /** x, y: cursor. The pair flips to its left and moves up when it would leave the screen. */
    public static void draw(GuiGraphics graphics, ItemStack stack, List<Component> shop, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        List<FormattedCharSequence> itemText = wrap(mc.font, itemLines(mc, stack), ITEM_WIDTH);
        List<FormattedCharSequence> shopText = wrap(mc.font, shop, SHOP_WIDTH);
        int shopX = width(mc.font, itemText) + 2 * FRAME + GAP;
        int total = shopX + width(mc.font, shopText);
        int left = x + CURSOR;
        if (left + total + FRAME > graphics.guiWidth()) left = x - CURSOR - total;
        left = Math.max(left, FRAME);
        List<Keyword> keywords =
                KeywordTooltip.keywordsOf(
                        stack);
        if (!keywords.isEmpty())
            left -=
                    KeywordTooltip.shiftForColumn(
                            graphics.guiWidth(),
                            left - FRAME,
                            left + total +
                                    FRAME);
        int height = Math.max(height(itemText), height(shopText));
        int top = Mth.clamp(y - CURSOR, FRAME, Math.max(FRAME, graphics.guiHeight() - height - FRAME));
        drawAt(graphics, mc.font, itemText, left, top);
        drawAt(graphics, mc.font, shopText, left + shopX, top);
        if (!keywords.isEmpty())
            KeywordTooltip.draw(graphics,
                    mc.font, keywords,
                    new KeywordColumns.Anchor(
                            left - FRAME,
                            left + total +
                                    FRAME,
                            top - FRAME));
    }

    /**
     * What something the shop sells costs.
     */
    public static List<Component> buying(
            int price, int gold, boolean sold) {
        if (sold) return List.of(Component.translatable("shop.susu609.sold").withStyle(ChatFormatting.GRAY));
        List<Component> lines =
                new ArrayList<>(List.of(
                Component.translatable("shop.susu609.tip.price", price).withStyle(ChatFormatting.GOLD),
                Component.translatable(
                        "screen.susu609.shop" +
                                ".have",
                        gold).withStyle(
                        ChatFormatting.GRAY)));
        if (gold < price)
            lines.add(Component.translatable(
                    "shop.susu609.tip.missing",
                    price - gold).withStyle(
                    ChatFormatting.RED));
        return lines;
    }

    /** For something the player owns. */
    public static List<Component> selling(ItemStack stack) {
        if (stack.is(ShopPrices.CURRENCY))
            return List.of(Component.translatable("shop.susu609.tip.currency").withStyle(ChatFormatting.GOLD));
        if (!ShopPrices.accepted(stack))
            return List.of(Component.translatable("shop.susu609.tip.refused").withStyle(ChatFormatting.RED));
        ShopPrices.Quote quote = ShopPrices.quote(stack);
        List<Component> lines = new ArrayList<>();
        lines.add(quote.sellable()
                ? Component.translatable("shop.susu609.tip.sells", quote.gold()).withStyle(ChatFormatting.GOLD)
                : Component.translatable("shop.susu609.tip.too_few").withStyle(ChatFormatting.RED));
        if (quote.perGold() > 1)
            lines.add(Component.translatable("shop.susu609.tip.rate", quote.perGold()).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /** The item's own tooltip, with count and condition. */
    static List<Component> itemLines(
            Minecraft mc, ItemStack stack) {
        List<Component> lines = new ArrayList<>(stack.getTooltipLines(mc.player, TooltipFlag.NORMAL));
        if (stack.getCount() > 1) lines.set(0, lines.get(0).copy().append(" ×" + stack.getCount()));
        // The durability bar is enough for a
        // Relic.
        if (stack.isDamageableItem() && !(stack.getItem() instanceof RelicItem))
            lines.add(1, Component.translatable("shop.susu609.durability",
                    Math.round(100 * ShopPrices.durability(stack))).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    static List<FormattedCharSequence> wrap(
            Font font, List<Component> lines,
            int width) {
        return lines.stream().flatMap(line -> line.getString().isEmpty()
                ? Stream.of(FormattedCharSequence.EMPTY) : font.split(line, width).stream()).toList();
    }

    static int width(Font font,
                     List<FormattedCharSequence> lines) {
        return lines.stream().mapToInt(font::width).max().orElse(0);
    }

    /** Same as vanilla: 10 px per line, 2 more below the first. */
    static int height(List<FormattedCharSequence> lines) {
        return lines.size() == 1 ? 8 : 2 + lines.size() *
                10;
    }

    static void drawAt(GuiGraphics graphics,
                       Font font,
                       List<FormattedCharSequence> lines,
                       int x, int y) {
        graphics.renderTooltip(font, lines, (screenWidth, screenHeight, mouseX, mouseY, width, height) ->
                new Vector2i(x, y), x, y);
    }
}
