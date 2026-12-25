package net.susu609.the8dungeon.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.datagen.RuneDescriber;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every registered Rune must have its name and description in each lang file the game loads.
 */
@GameTestHolder("susu609")
@PrefixGameTestTemplate(false)
public class RuneLangGameTests {
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?s");

    @GameTest(template = "empty", batch = "rune_lang")
    public static void everyRuneIsTranslated(GameTestHelper h) throws IOException {
        for (String code : List.of("en_us", "vi_vn")) {
            JsonObject lang = lang(code);
            for (RuneDefinition rune : RuneRegistry.all()) {
                String label = code + " " + rune.id() + ": ";
                h.assertTrue(lang.has("rune." + Susu609Mod.MODID + "." + rune.id()), label + "missing name");

                var text = (TranslatableContents) RuneDescriber.describe(rune).getContents();
                h.assertTrue(!text.getKey().endsWith(".unsupported"), label + "RuneDescriber has no text for it");
                h.assertTrue(lang.has(text.getKey()), label + "missing " + text.getKey());
                h.assertTrue(argumentsUsed(lang.get(text.getKey()).getAsString()) == text.getArgs().length,
                        label + "wrong placeholders in " + text.getKey());
            }
        }
        h.succeed();
    }

    /** Highest argument a pattern reads: "%3$s" is 3, two plain "%s" are 2. */
    private static int argumentsUsed(String pattern) {
        Matcher m = PLACEHOLDER.matcher(pattern);
        int plain = 0, max = 0;
        while (m.find()) max = Math.max(max, m.group(1) == null ? ++plain : Integer.parseInt(m.group(1)));
        return max;
    }

    // Read the file itself: a server only loads en_us, so Language cannot check vi_vn.
    private static JsonObject lang(String code) throws IOException {
        String path = "/assets/" + Susu609Mod.MODID + "/lang/" + code + ".json";
        try (InputStream in = Objects.requireNonNull(Susu609Mod.class.getResourceAsStream(path), path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
