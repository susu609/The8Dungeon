package net.susu609.the8dungeon.datagen;

import com.google.common.hash.Hashing;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.rune.Halo;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import org.jetbrains.annotations.NotNull;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Với mỗi Rune trong RuneRegistry, xuất vào
 * src/generated/resources:
 *  - assets/susu609/textures/rune/halo/
 *  &lt;nhóm&gt;.png: 6 Halo 18x18 dùng chung
 *  - assets/susu609/textures/item/rune/&lt;
 *  id&gt;_core.png: chữ Rune 64x64 (Core x4)
 *  , nền trong suốt
 *  - assets/susu609/models/item/rune.json:
 *  model rỗng, RuneItemRenderer vẽ Rune 2D
 *  - assets/susu609/lang_fragments/rune_{
 *  en_us,vi_vn}.json (tên + tooltip, để gộp
 *  tay)
 *  - data/susu609/runes/&lt;id&gt;.json
 *  (manifest kiểu HTML để tra cứu/kiểm tra)
 * CachedOutput chỉ ghi khi bytes đổi.
 */
public class RuneTextureProvider
        implements DataProvider {
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting()
                    .create();
    private final PackOutput output;

    public RuneTextureProvider(
            PackOutput output) {
        this.output = output;
    }

    @Override
    public @NotNull CompletableFuture<?> run(
            @NotNull CachedOutput cache) {
        return CompletableFuture.runAsync(
                () -> {
                    try {
                        generate(cache);
                    } catch (IOException e) {
                        throw new UncheckedIOException(
                                e);
                    }
                });
    }

    private static JsonArray vec(double x,
                                 double y,
                                 double z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }

    private static JsonObject transform(
            double[] r, double[] t, double s) {
        JsonObject o = new JsonObject();
        o.add("rotation",
                vec(r[0], r[1], r[2]));
        o.add("translation",
                vec(t[0], t[1], t[2]));
        o.add("scale", vec(s, s, s));
        return o;
    }

    /**
     * Same values as minecraft:item/generated.
     */
    private static JsonObject generatedDisplay() {
        double[] zero = {0, 0, 0};
        JsonObject d = new JsonObject();
        d.add("ground", transform(zero,
                new double[]{0, 2, 0}, 0.5));
        d.add("head", transform(
                new double[]{0, 180, 0},
                new double[]{0, 13, 7}, 1));
        d.add("thirdperson_righthand",
                transform(zero,
                        new double[]{0, 3, 1},
                        0.55));
        d.add("firstperson_righthand",
                transform(new double[]{0, -90,
                                25},
                        new double[]{1.13, 3.2,
                                1.13}, 0.68));
        d.add("fixed", transform(
                new double[]{0, 180, 0}, zero,
                1));
        return d;
    }

    /**
     * "builtin/entity" hands the drawing to
     * RuneItemRenderer; the model only
     * places the item.
     */
    private static JsonObject flatModel() {
        JsonObject model = new JsonObject(),
                textures = new JsonObject();
        model.addProperty("parent",
                "builtin/entity");
        model.addProperty("gui_light", "front");
        textures.addProperty("particle",
                Susu609Mod.MODID +
                        ":item/rune" +
                        "/might_core");
        model.add("textures", textures);
        model.add("display",
                generatedDisplay());
        return model;
    }

    /**
     * Outside textures/item: that folder
     * goes into the block atlas, where 18x18
     * would cost mipmaps.
     */
    private static String haloPath(Halo halo) {
        return "rune/halo/" + halo.name()
                .toLowerCase(Locale.ROOT);
    }

    private void generate(CachedOutput cache)
            throws IOException {
        Path assets = output.getOutputFolder(
                        PackOutput.Target.RESOURCE_PACK)
                .resolve(Susu609Mod.MODID);
        Path data = output.getOutputFolder(
                        PackOutput.Target.DATA_PACK)
                .resolve(Susu609Mod.MODID);
        JsonObject en = new JsonObject(), vi =
                new JsonObject();
        Set<String> files = new HashSet<>();
        for (Halo h : Halo.values())
            png(cache, assets.resolve(
                    "textures/" + haloPath(h) +
                            ".png"),
                    RuneHaloArt.draw(h));

        for (RuneDefinition d :
                RuneRegistry.all()) {
            RuneVisualSpec spec =
                    RuneSemanticAnalyzer.analyze(
                            d);
            RuneTextureGenerator.Result r =
                    RuneTextureGenerator.generate(
                            spec);
            RuneTextureGenerator.Layers l =
                    RuneTextureGenerator.draw(
                            r); // chỉ dùng
            // lớp core
            String id = d.id();
            if (!files.add(id + "_core") ||
                    id.equals("halo"))
                throw new IllegalStateException(
                        "Trùng tên texture " +
                                "Rune: " +
                                id);

            png(cache, assets.resolve(
                            "textures/item" +
                                    "/rune/" + id +
                                    "_core" +
                                    ".png"),
                    l.core());

            String k =
                    "rune." + Susu609Mod.MODID +
                            "." + id;
            en.addProperty(k, d.name());
            vi.addProperty(k, d.name());

            JsonObject man = manifest(d, r);
            man.addProperty("halo",
                    Susu609Mod.MODID + ":" +
                            haloPath(
                                    d.effect().halo));
            man.addProperty("core",
                    Susu609Mod.MODID +
                            ":item/rune/" + id + "_core");
            json(cache, data.resolve(
                            "runes/" + id +
                                    ".json"),
                    man);
        }
        json(cache, assets.resolve(
                "models/item/rune.json"),
                flatModel());
        // en_us.json/vi_vn.json đang viết
        // tay trong src/main/resources: sinh
        // cùng đường dẫn sẽ trùng file.
        json(cache, assets.resolve(
                        "lang_fragments" +
                                "/rune_en_us" +
                                ".json"),
                en);
        json(cache, assets.resolve(
                        "lang_fragments" +
                                "/rune_vi_vn" +
                                ".json"),
                vi);
    }

    private static JsonObject manifest(
            RuneDefinition d,
            RuneTextureGenerator.Result r) {
        JsonObject m = new JsonObject();
        m.addProperty("id", d.id());
        m.addProperty("generator",
                "rune-forge-0.7.3 (java port)");
        JsonObject origin = new JsonObject();
        origin.addProperty("effect",
                d.effect().name().toLowerCase(
                        Locale.ROOT));
        origin.addProperty("mode",
                d.mode().name().toLowerCase(
                        Locale.ROOT));
        origin.addProperty("id", d.id());
        m.add("semanticOrigin", origin);
        JsonObject params = new JsonObject();
        d.params().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(
                        e -> params.addProperty(
                                e.getKey(),
                                e.getValue()));
        m.add("params", params);
        m.addProperty("roundDown",
                d.roundDown());
        for (Map.Entry<String, Object> e :
                RuneTextureGenerator.presetInfo()
                .entrySet()) {
            if (e.getValue() instanceof Number n)
                m.addProperty(e.getKey(), n);
            else if (e.getValue() instanceof Boolean b)
                m.addProperty(e.getKey(), b);
            else m.addProperty(e.getKey(),
                        String.valueOf(
                                e.getValue()));
        }
        m.addProperty("category",
                r.spec().halo().name()
                        .toLowerCase(
                                Locale.ROOT));
        m.addProperty("archetype",
                d.mode().archetype);
        m.addProperty("layout",
                d.mode().layout);
        m.addProperty("trigger",
                d.mode().trigger);
        m.addProperty("condition",
                d.mode().condition);
        m.addProperty("target",
                d.mode().target);
        m.addProperty("behavior",
                d.mode().behavior);
        m.addProperty("coreStyle",
                r.spec().letters());
        m.addProperty("seed", r.spec().seed());
        m.addProperty("variant", r.variant());
        JsonArray ts = new JsonArray();
        for (RuneTextureGenerator.Transform t : r.transforms()) {
            JsonObject o = new JsonObject();
            o.addProperty("r", t.r());
            o.addProperty("m", t.m());
            o.addProperty("x", t.x());
            o.addProperty("y", t.y());
            ts.add(o);
        }
        m.add("transforms", ts);
        JsonArray ap = new JsonArray();
        r.appliedMarks().forEach(ap::add);
        JsonArray sk = new JsonArray();
        r.skippedMarks().forEach(sk::add);
        m.add("appliedMarks", ap);
        m.add("skippedMarks", sk);
        JsonObject q = getQ(r);
        m.add("quality", q);
        m.addProperty("clippedPixels",
                r.clipped());
        return m;
    }

    private static @NotNull JsonObject getQ(
            RuneTextureGenerator.Result r) {
        JsonObject q = new JsonObject();
        q.addProperty("score",
                r.quality().score());
        q.addProperty("density",
                r.quality().density());
        q.addProperty("blocks",
                r.quality().blocks());
        q.addProperty("retained",
                r.quality().retained());
        q.addProperty("distinct",
                r.quality().distinct());
        q.addProperty("components",
                r.quality().components());
        q.addProperty("w", r.quality().w());
        q.addProperty("h", r.quality().h());
        return q;
    }

    private static void png(CachedOutput cache,
                            Path path,
                            BufferedImage img)
            throws IOException {
        ByteArrayOutputStream out =
                new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        byte[] bytes = out.toByteArray();
        cache.writeIfNeeded(path, bytes,
                //'sha1()' is deprecated
                Hashing.sha1()
                        .hashBytes(bytes));
    }

    private static void json(CachedOutput cache,
                             Path path,
                             JsonObject o)
            throws IOException {
        byte[] bytes = GSON.toJson(o).getBytes(
                StandardCharsets.UTF_8);
        cache.writeIfNeeded(path, bytes,
                //'sha1()' is deprecated
                Hashing.sha1()
                        .hashBytes(bytes));
    }

    @Override
    public @NotNull String getName() {
        return "Rune textures (Rune Forge 0.7" +
                ".3)";
    }
}
