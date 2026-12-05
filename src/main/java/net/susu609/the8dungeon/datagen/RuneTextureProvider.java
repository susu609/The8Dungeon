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
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;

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
 *  - assets/susu609/textures/item/rune/halo
 *  /&lt;nhóm&gt;.png: 6 lớp nền Halo dùng chung
 *  - assets/susu609/textures/item/rune/&lt;
 *  id&gt;_core.png: chữ Rune 64x64 (Core x4)
 *  , nền trong suốt
 *  - assets/susu609/models/item/rune/&lt;
 *  id&gt;.json: layer0 = halo nhóm, layer1 =
 *  core (Minecraft tự vẽ chồng)
 *  - assets/susu609/models/item/rune.json:
 *  model gốc của item, overrides theo
 *  predicate susu609:rune
 *  (Texture phải nằm dưới textures/item/ thì
 *  atlas item mới nạp.)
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
    public CompletableFuture<?> run(
            CachedOutput cache) {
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
        for (net.susu609.the8dungeon.rune.Halo h : net.susu609.the8dungeon.rune.Halo.values())
            png(cache, assets.resolve(
                            "textures/item" +
                                    "/rune" +
                                    "/halo/" +
                                    h.name()
                                            .toLowerCase(
                                                    Locale.ROOT) +
                                    ".png"),
                    RuneTextureGenerator.drawSharedHalo(
                            h));
        JsonArray overrides = new JsonArray();
        int index = 0;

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

            String halo = d.effect().halo.name()
                    .toLowerCase(Locale.ROOT);
            JsonObject model = new JsonObject(),
                    tex = new JsonObject();
            model.addProperty("parent",
                    "item/generated");
            tex.addProperty("layer0",
                    Susu609Mod.MODID +
                            ":item/rune/halo/" +
                            halo);
            tex.addProperty("layer1",
                    Susu609Mod.MODID +
                            ":item/rune/" + id +
                            "_core");
            model.add("textures", tex);
            json(cache, assets.resolve(
                    "models/item/rune/" + id +
                            ".json"), model);

            JsonObject ov = new JsonObject(),
                    pred = new JsonObject();
            pred.addProperty(
                    Susu609Mod.MODID + ":rune",
                    ++index); // =
            // RuneRegistry.index(id) + 1
            ov.add("predicate", pred);
            ov.addProperty("model",
                    Susu609Mod.MODID +
                            ":item/rune/" + id);
            overrides.add(ov);

            String k =
                    "rune." + Susu609Mod.MODID +
                            "." + id;
            en.addProperty(k, d.name());
            en.addProperty(k + ".tooltip",
                    RuneDescriber.describe(d,
                            false));
            vi.addProperty(k, d.name());
            vi.addProperty(k + ".tooltip",
                    RuneDescriber.describe(d,
                            true));

            JsonObject man = manifest(d, r);
            man.addProperty("halo",
                    Susu609Mod.MODID +
                            ":item/rune/halo/" +
                            halo);
            man.addProperty("core",
                    Susu609Mod.MODID +
                            ":item/rune/" + id +
                            "_core");
            man.addProperty("model",
                    Susu609Mod.MODID +
                            ":item/rune/" + id);
            json(cache, data.resolve(
                            "runes/" + id +
                                    ".json"),
                    man);
        }
        // Model gốc: không NBT -> chỉ Halo
        // offense; có NBT -> override sang
        // model của Rune.
        JsonObject root = new JsonObject(),
                rootTex = new JsonObject();
        root.addProperty("parent",
                "item/generated");
        rootTex.addProperty("layer0",
                Susu609Mod.MODID +
                        ":item/rune/halo" +
                        "/offense");
        root.add("textures", rootTex);
        root.add("overrides", overrides);
        json(cache, assets.resolve(
                "models/item/rune.json"), root);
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
        m.add("quality", q);
        m.addProperty("clippedPixels",
                r.clipped());
        return m;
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
                Hashing.sha1()
                        .hashBytes(bytes));
    }

    @Override
    public String getName() {
        return "Rune textures (Rune Forge 0.7" +
                ".3)";
    }
}
