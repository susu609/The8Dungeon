import net.susu609.the8dungeon.datagen.RuneTextureGenerator;
import net.susu609.the8dungeon.datagen.RuneVisualSpec;
import net.susu609.the8dungeon.rune.RuneEffectType;
import net.susu609.the8dungeon.rune.RuneMode;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/**
 * So bản port Java với golden sinh từ HTML v0.7.3 (golden_from_html.js).
 * Chạy: javac -d out <các file rune/ + datagen/ không phụ thuộc MC> RuneGoldenTest.java
 *       java -cp out RuneGoldenTest tools/rune-datagen/golden-v0.7.3.json [thư mục stat-runes giải nén]
 */
public class RuneGoldenTest {
    // STARTERS của HTML: id -> effect, mode, glyph
    static final Map<String, String[]> STARTERS = new LinkedHashMap<>();
    static {
        String[][] s = {{"might","str","boost","ST"},{"precision","damage","full_charge","PK"},{"execution","damage","low_enemy","EX"},
            {"momentum","damage","stacking","MR"},{"vitality","con","boost","VT"},{"guard","reduction","passive","GD"},
            {"resolve","knockback","passive","RL"},{"last_stand","reduction","low_self","LS"},{"renewal","heal","room_clear","RN"},
            {"harvest","heal","kill","HT"},{"breath","stamina_regen","passive","BR"},{"efficiency","stamina_cost","boost","EF"},
            {"wisdom","int","boost","WI"},{"soul","cha","boost","SL"},{"fortune","lck","boost","FN"},{"flow","mana_cost","boost","FW"}};
        for (String[] r : s) STARTERS.put(r[0], new String[]{r[1], r[2], r[3]});
    }

    public static void main(String[] a) throws Exception {
        String json = Files.readString(Path.of(a[0]));
        String[] objs = json.substring(2, json.length() - 2).split("\\},\\{\"key\"");
        int pass = 0, fail = 0;
        for (String o0 : objs) {
            String o = o0.startsWith("\"key\"") ? o0 : "\"key\"" + o0;
            String key = str(o, "key");
            String[] p = key.split(":");
            RuneVisualSpec spec;
            if (p[0].equals("preset")) {
                String[] st = STARTERS.get(p[1]);
                spec = RuneVisualSpec.of(p[1], st[2], eff(st[0]), RuneMode.valueOf(st[1].toUpperCase()));
            } else spec = RuneVisualSpec.of(p[1] + "_" + p[2], eff(p[1]).glyphs, eff(p[1]), RuneMode.valueOf(p[2].toUpperCase()));
            String err;
            try {
                var r = RuneTextureGenerator.generate(spec);
                List<Integer> core = new TreeSet<>(r.core()).stream().toList();
                String auraHash = sha1(new TreeSet<>(r.aura()).stream().map(String::valueOf).collect(Collectors.joining(",")));
                List<String> diffs = new ArrayList<>();
                if (!core.equals(ints(o, "core"))) diffs.add("core");
                if (!auraHash.equals(str(o, "auraHash"))) diffs.add("aura");
                if (r.variant() != Integer.parseInt(num(o, "variant"))) diffs.add("variant");
                if (r.quality().score() != Integer.parseInt(num(o, "score"))) diffs.add("score " + r.quality().score() + "!=" + num(o, "score"));
                if (!r.appliedMarks().equals(strs(o, "marks"))) diffs.add("marks " + r.appliedMarks());
                err = diffs.isEmpty() ? null : String.join(", ", diffs);
            } catch (IllegalStateException e) { err = o.contains("\"ok\":false") ? null : e.getMessage(); }
            if (err == null) pass++; else { fail++; System.out.println("FAIL " + key + ": " + err); }
        }
        System.out.println("Golden HTML: " + pass + " khớp, " + fail + " lệch");

        // Ảnh tham chiếu 7 Rune stat: so RGBA từng pixel.
        if (a.length > 1) {
            String[][] stat = {{"might","STR","ST"},{"finesse","DEX","DX"},{"vitality","CON","VT"},{"wisdom","INT","WI"},
                    {"celerity","SPD","SP"},{"soul","CHA","SL"},{"fortune","LCK","FN"}};
            for (String[] s : stat) {
                var l = RuneTextureGenerator.draw(RuneTextureGenerator.generate(
                        RuneVisualSpec.of(s[0], s[2], RuneEffectType.valueOf(s[1]), RuneMode.BOOST)));
                Map<String, BufferedImage> mine = Map.of("", l.combined(), "_core", l.core(), "_aura", l.aura());
                for (var e : mine.entrySet()) {
                    BufferedImage ref = ImageIO.read(new File(a[1] + "/" + s[0] + "/" + s[0] + e.getKey() + ".png"));
                    int diff = 0;
                    for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                        int p1 = ref.getRGB(x, y), p2 = e.getValue().getRGB(x, y);
                        if (p1 != p2 && !((p1 >>> 24) == 0 && (p2 >>> 24) == 0)) diff++;
                    }
                    System.out.println("RGBA " + s[0] + e.getKey() + ".png: " + (diff == 0 ? "khớp" : diff + " pixel lệch"));
                }
            }
        }
        // Chạy hai lần phải giống nhau.
        var spec = RuneVisualSpec.of("momentum", "MR", RuneEffectType.DAMAGE, RuneMode.STACKING);
        if (!RuneTextureGenerator.generate(spec).core().equals(RuneTextureGenerator.generate(spec).core()))
            throw new AssertionError("Không xác định");
        if (fail > 0) System.exit(1);
    }

    static RuneEffectType eff(String k) { return RuneEffectType.valueOf(k.toUpperCase()); }
    static String str(String o, String k) { Matcher m = Pattern.compile("\"" + k + "\":\"([^\"]*)\"").matcher(o); return m.find() ? m.group(1) : null; }
    static String num(String o, String k) { Matcher m = Pattern.compile("\"" + k + "\":(-?\\d+)").matcher(o); m.find(); return m.group(1); }
    static List<Integer> ints(String o, String k) {
        Matcher m = Pattern.compile("\"" + k + "\":\\[([^\\]]*)\\]").matcher(o); m.find();
        return m.group(1).isEmpty() ? List.of() : Arrays.stream(m.group(1).split(",")).map(Integer::valueOf).toList();
    }
    static List<String> strs(String o, String k) {
        Matcher m = Pattern.compile("\"" + k + "\":\\[([^\\]]*)\\]").matcher(o); m.find();
        return m.group(1).isEmpty() ? List.of() : Arrays.stream(m.group(1).split(",")).map(x -> x.replace("\"", "")).toList();
    }
    static String sha1(String s) throws Exception {
        StringBuilder b = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-1").digest(s.getBytes())) b.append(String.format("%02x", x));
        return b.toString();
    }
}
