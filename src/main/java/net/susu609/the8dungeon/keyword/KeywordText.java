package net.susu609.the8dungeon.keyword;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.susu609.the8dungeon.Susu609Mod;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Colors a description: [id] becomes the
 * keyword in its color, every number becomes
 * white.
 * Only for tooltips: it reads the language
 * of the side it runs on.
 */
public final class KeywordText {
    /**
     * Start of the insertion text that marks
     * a keyword inside a finished tooltip.
     */
    static final String MARK =
            Susu609Mod.MODID + ":keyword/";
    private static final String DECIMAL_KEY =
            "keyword." + Susu609Mod.MODID +
                    ".decimal_point";
    /**
     * [id], or a placeholder with the signs
     * that belong to its number: +%1$s%%,
     * %s/%s.
     */
    private static final Pattern TOKEN =
            Pattern.compile(
                    "\\[(\\w+)]|([+-]?)%(?:" +
                            "(\\d+)\\$)?s" +
                            "(%%|/(?=%))?|%%");

    private KeywordText() {
    }

    /**
     * text: a translatable component. Its
     * arguments may be numbers, texts or
     * components.
     */
    public static MutableComponent style(
            Component text,
            ChatFormatting base) {
        if (!(text.getContents() instanceof TranslatableContents contents))
            return text.copy().withStyle(base);
        String pattern = Language.getInstance()
                .getOrDefault(
                        contents.getKey());
        MutableComponent result =
                Component.empty()
                        .withStyle(base);
        Matcher token = TOKEN.matcher(pattern);
        int from = 0, plain = 0;
        while (token.find()) {
            result.append(
                    pattern.substring(from,
                            token.start()));
            from = token.end();
            if (token.group(1) != null)
                result.append(
                        keyword(token.group(
                                1)));
            else if (token.group().equals("%%"))
                result.append("%");
            else result.append(argument(token,
                        contents.getArgs(),
                        token.group(3) == null ?
                                plain++ :
                                Integer.parseInt(
                                        token.group(
                                                3)) -
                                        1));
        }
        return result.append(
                pattern.substring(from));
    }

    private static Component keyword(
            String id) {
        Keyword keyword = Keyword.byId(id);
        return keyword == null ?
                Component.literal(
                        "[" + id + "]") :
                keyword.label();
    }

    private static Component argument(
            Matcher token, Object[] args,
            int index) {
        if (index >= args.length)
            return Component.literal(
                    token.group());
        if (args[index] instanceof Component component)
            return component;
        String after =
                token.group(4) == null ? "" :
                        token.group(4)
                                .replace("%%",
                                        "%");
        return Component.literal(
                token.group(2) +
                        number(args[index]) +
                        after).withStyle(
                ChatFormatting.WHITE);
    }

    /**
     * At most two decimals, with the decimal
     * point of the language.
     */
    private static String number(Object value) {
        if (!(value instanceof Number number))
            return String.valueOf(value);
        String digits = new BigDecimal(
                number.toString()).setScale(2,
                        RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
        return digits.replace(".",
                Language.getInstance()
                        .getOrDefault(
                                DECIMAL_KEY));
    }

    /**
     * Keywords of a tooltip in reading
     * order, each once.
     */
    public static List<Keyword> keywordsIn(
            List<Component> lines) {
        Set<Keyword> found =
                new LinkedHashSet<>();
        for (Component line : lines)
            line.visit((style, part) -> {
                String mark =
                        style.getInsertion();
                Keyword keyword =
                        mark != null &&
                                mark.startsWith(
                                        MARK)
                                ? Keyword.byId(
                                mark.substring(
                                        MARK.length())) :
                                null;
                if (keyword != null)
                    found.add(keyword);
                return Optional.empty();
            }, Style.EMPTY);
        return new ArrayList<>(found);
    }
}
