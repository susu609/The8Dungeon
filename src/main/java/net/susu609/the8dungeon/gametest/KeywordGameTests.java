package net.susu609.the8dungeon.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.keyword.KeywordColumns;
import net.susu609.the8dungeon.keyword.KeywordText;
import net.susu609.the8dungeon.keyword.PanelPlace;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keywords in descriptions and the place of
 * their tooltips.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class KeywordGameTests {
    private static final Pattern TOKEN =
            Pattern.compile("\\[(\\w+)]");

    @GameTest(template = "empty",
            batch = "keyword")
    public static void everyKeywordIsTranslatedWithoutNumbers(
            GameTestHelper h)
            throws IOException {
        for (String code : List.of("en_us",
                "vi_vn")) {
            JsonObject lang = lang(code);
            for (Keyword keyword :
                    Keyword.values()) {
                String label = code + " " +
                        keyword.id() + ": ";
                h.assertTrue(lang.has(
                                keyword.nameKey()) &&
                                lang.has(
                                        keyword.descriptionKey()),
                        label + "missing");
                String text = lang.get(
                                keyword.descriptionKey())
                        .getAsString()
                        .replaceAll("%\\d\\$s",
                                "");
                h.assertFalse(
                        text.matches(".*\\d.*"),
                        label +
                                "number " +
                                "written in " +
                                "the lang " +
                                "file");
            }
            for (Map.Entry<String,
                    JsonElement> entry :
                    lang.entrySet()) {
                Matcher token = TOKEN.matcher(
                        entry.getValue()
                                .getAsString());
                while (token.find())
                    h.assertTrue(Keyword.byId(
                                    token.group(1)) !=
                                    null,
                            code + " " +
                                    entry.getKey() +
                                    ": unknown " +
                                    token.group());
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "keyword")
    public static void tooltipsListTheirKeywords(
            GameTestHelper h) {
        expect(h,
                tooltip(ModItemsRegistry.WORN_WHETSTONE.get()
                        .getDefaultInstance()),
                Keyword.COMBAT, Keyword.ON_HIT,
                Keyword.BLEEDING,
                Keyword.CHARGE);
        expect(h,
                tooltip(ModItemsRegistry.EMBER_WAND.get()
                        .getDefaultInstance()),
                Keyword.BURN, Keyword.COOLDOWN);
        expect(h, tooltip(RuneItem.of(
                ModItemsRegistry.RUNE.get(),
                "might")), Keyword.STR);
        String bell =
                tooltip(ModItemsRegistry.RUSTY_BELL.get()
                        .getDefaultInstance()).get(
                        1).getString();
        h.assertTrue(bell.startsWith(
                        "Stun (1 to 0.3 s) " +
                                "and Slow 30%" +
                                " (4 to 1 s)"),
                bell);
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "keyword")
    public static void numbersAreWhite(
            GameTestHelper h) {
        List<String> white = new ArrayList<>();
        Component text = KeywordText.style(
                Component.translatable(
                        "relic.susu609" +
                                ".recharge_rooms",
                        2, 3),
                ChatFormatting.GRAY);
        text.visit((style, part) -> {
            if (Objects.equals(style.getColor(),
                    TextColor.fromLegacyFormat(
                            ChatFormatting.WHITE)))
                white.add(part);
            return Optional.empty();
        }, Style.EMPTY);
        h.assertTrue(String.join("", white)
                        .equals("2/3"),
                "white: " + white);
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "keyword")
    public static void boxesStayOnTheScreen(
            GameTestHelper h) {
        List<Integer> heights =
                List.of(38, 38, 48, 38);
        for (int[] screen : new int[][]{
                {320, 240}, {480, 270},
                {640, 360}})
            for (int left = 4;
                 left + 150 < screen[0];
                 left += 7)
                for (int top = 4;
                     top < screen[1] - 60;
                     top += 9) {
                    var layout =
                            KeywordColumns.place(
                                    screen[0],
                                    screen[1],
                                    new KeywordColumns.Anchor(
                                            left,
                                            left +
                                                    150,
                                            top),
                                    138,
                                    heights);
                    check(h, screen, left,
                            layout, heights);
                }
        var layout =
                KeywordColumns.place(320, 240,
                        new KeywordColumns.Anchor(
                                4, 154, 100),
                        138,
                        List.of(48, 48, 48, 48,
                                48, 48, 48));
        h.assertTrue(
                layout.boxes().size() == 4 &&
                        layout.hint() != null,
                "7 boxes in one column: " +
                        layout);
        h.succeed();
    }

    @GameTest(template = "empty",
            batch = "keyword")
    public static void offerPanelNeverCoversTheItem(
            GameTestHelper h) {
        int width = 300, height = 190;
        for (int[] screen : new int[][]{
                {320, 240}, {480, 270},
                {640, 360}, {1920, 1080}})
            for (float half : new float[]{9, 30,
                    70})
                for (float x = half;
                     x < screen[0] - half;
                     x += 13)
                    for (float y = 0;
                         y < screen[1];
                         y += 17) {
                        PanelPlace p =
                                PanelPlace.beside(
                                        screen[0],
                                        screen[1],
                                        new PanelPlace.Item(
                                                x -
                                                        half,
                                                y -
                                                        half,
                                                x +
                                                        half,
                                                y +
                                                        half),
                                        width,
                                        height,
                                        0.8F);
                        float right = p.x() +
                                width *
                                        p.scale();
                        h.assertTrue(
                                p.scale() > 0 &&
                                        (p.x() >=
                                                x +
                                                        half ||
                                                right <=
                                                        x -
                                                                half),
                                "covers the item: " +
                                        p);
                        h.assertTrue(
                                p.x() > 3.9 &&
                                        right <
                                                screen[0] -
                                                        3.9 &&
                                        p.y() >
                                                3.9 &&
                                        p.y() +
                                                height *
                                                        p.scale() <
                                                screen[1] -
                                                        3.9,
                                "off screen: " +
                                        p);
                    }
        h.succeed();
    }

    private static void check(GameTestHelper h,
                              int[] screen,
                              int left,
                              KeywordColumns.Layout layout,
                              List<Integer> heights) {
        for (int i = 0;
             i < layout.boxes().size(); i++) {
            KeywordColumns.Box box =
                    layout.boxes().get(i);
            h.assertTrue(box.x() >= 4 &&
                            box.x() + 138 <=
                                    screen[0] - 4 &&
                            box.y() >= 4
                            &&
                            box.y() + heights.get(i) <=
                                    screen[1] - 4,
                    "off screen: " + box);
            h.assertTrue(
                    box.x() >= left + 150 ||
                            box.x() + 138 <=
                                    left,
                    "covers the tooltip: " + box);
        }
    }

    private static List<Component> tooltip(
            ItemStack stack) {
        return stack.getTooltipLines(null,
                TooltipFlag.NORMAL);
    }

    private static void expect(GameTestHelper h,
                               List<Component> lines,
                               Keyword... wanted) {
        List<Keyword> found =
                KeywordText.keywordsIn(lines);
        h.assertTrue(
                found.equals(List.of(wanted)),
                "wanted " + List.of(wanted) +
                        ", found " + found);
    }

    // Read the file itself: a server only
    // loads en_us.
    private static JsonObject lang(String code)
            throws IOException {
        String path =
                "/assets/susu609/lang/" + code +
                        ".json";
        try (var in = Objects.requireNonNull(
                KeywordGameTests.class.getResourceAsStream(
                        path), path)) {
            return JsonParser.parseReader(
                            new InputStreamReader(in,
                                    StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }
}
