package net.susu609.the8dungeon.datagen;

import net.susu609.the8dungeon.rune.Halo;

import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.DoubleSupplier;

/**
 * Bản port 1:1 thuật toán pixel của
 * rune-forge-v0.7.3.html (Java 17 thuần,
 * không cần Minecraft/trình duyệt).
 * Thứ tự giống HTML: generate(true) -> 180
 * ứng viên từ rng(seed) -> sculpt = compose
 * -> transformMarks -> carve
 * -> evaluate -> sắp xếp -> lấy mẫu đầu;
 * Halo = aura(category, core). Tên hàm giữ
 * như HTML để dễ đối chiếu.
 */
public final class RuneTextureGenerator {
    // ===== DEFAULT_PRESET đã chốt (không tự
    // đổi) =====
    private static final int SIZE = 64, N = 16,
            SCALE = 4;
    private static final int SEGMENTS = 6,
            RADIUS = 25, THICKNESS = 4,
            SHARPNESS = 50, CURVATURE = 20,
            FRAGMENTATION = 20, CLEARANCE = 1,
            ROTATION = 0;
    private static final double OPACITY = 0.5;
    private static final boolean DETAIL = true;
    private static final int CORE_COLOR =
            0xF2CE78, HALO_COLOR = 0x9993A5;
    // generateSemantic() đặt các giá trị này
    // cố định.
    private static final int GAP = -1,
            FRAGMENT = 40, CANDIDATES = 180;
    private static final String REFINE =
            "balanced";
    // ===== GLYPHS: chép nguyên từ HTML
    // (Illageralt) =====
    private static final Map<Character,
            String[]>
            GLYPHS = Map.ofEntries(
            Map.entry('A', new String[]{"00110",
                    "01001", "01001", "01001",
                    "01001", "01001", "11001"}),
            Map.entry('B', new String[]{"00100",
                    "00100", "00100", "01010",
                    "01010", "10001", "11111"}),
            Map.entry('C', new String[]{"11100",
                    "00100", "00100", "00100",
                    "00100", "00100", "00011"}),
            Map.entry('D', new String[]{"11111",
                    "00100", "00100", "00100",
                    "01110", "01010", "11111"}),
            Map.entry('E', new String[]{"10000",
                    "10111", "10100", "11100",
                    "10100", "10111", "10000"}),
            Map.entry('F', new String[]{"11111",
                    "00000", "01010", "01010",
                    "01010", "01010", "01010"}),
            Map.entry('G',
                    new String[]{"111111",
                            "001001", "001001",
                            "001001", "000001",
                            "000001",
                            "000001"}),
            Map.entry('H', new String[]{"11111",
                    "00000", "11111", "00100",
                    "10101", "00100", "00100"}),
            Map.entry('I', new String[]{"11111",
                    "00100", "00100", "00000",
                    "00100", "00100", "00100"}),
            Map.entry('J', new String[]{"00001",
                    "11101", "10101", "10101",
                    "10101", "11101", "00001"}),
            Map.entry('K', new String[]{"01010",
                    "01010", "11111", "01010",
                    "01010", "01010", "01010"}),
            Map.entry('L', new String[]{"11111",
                    "00100", "00100", "00100",
                    "00100", "00100", "11111"}),
            Map.entry('M', new String[]{"11101",
                    "10001", "10001", "11110",
                    "10001", "10001", "11101"}),
            Map.entry('N', new String[]{"00100",
                    "11111", "00100", "00100",
                    "01110", "00100", "00100"}),
            Map.entry('O', new String[]{"01110",
                    "10001", "10001", "10001",
                    "01110", "10001", "10001"}),
            Map.entry('P',
                    new String[]{"1001", "1001",
                            "1010", "1100",
                            "1000", "1000",
                            "1000"}),
            Map.entry('Q', new String[]{"01110",
                    "10001", "10101", "10001",
                    "01110", "10001", "10001"}),
            Map.entry('R', new String[]{"00100",
                    "10101", "10101", "11111",
                    "10101", "10101", "00100"}),
            Map.entry('S', new String[]{"11111",
                    "00100", "00100", "01110",
                    "10001", "10001", "01110"}),
            Map.entry('T', new String[]{"01110",
                    "10001", "10101", "00100",
                    "00100", "11111", "00100"}),
            Map.entry('U', new String[]{"01110",
                    "01010", "01010", "01010",
                    "11111", "01010", "01010"}),
            Map.entry('V', new String[]{"01010",
                    "01010", "01010", "01010",
                    "01110", "00000", "11111"}),
            Map.entry('W', new String[]{"10101",
                    "10101", "10101", "10101",
                    "11111", "00000", "11111"}),
            Map.entry('X',
                    new String[]{"1001", "1001",
                            "1001", "0110",
                            "1010", "1010",
                            "1010"}),
            Map.entry('Y', new String[]{"11111",
                    "10001", "10001", "01110",
                    "00100", "00100", "00100"}),
            Map.entry('Z', new String[]{"00010",
                    "00101", "01001", "10001",
                    "10001", "10001", "10001"})
    );
    // ===== polys: chép nguyên từ HTML.
    // Defense = mẫu 12 (Hộ thành). =====
    private static final Map<Halo, double[][][]>
            POLYS = Map.of(
            Halo.OFFENSE, new double[][][]{
                    {{-1, -.5}, {-.42, -.18},
                            {0, 1.08},
                            {.42, -.18},
                            {1, -.5},
                            {.4, -.55},
                            {0, .12},
                            {-.4, -.55}}},
            Halo.DEFENSE, new double[][][]{
                    {{-0.98, -0.62},
                            {-0.98, 0.1},
                            {-0.68, 0.1},
                            {-0.68, 0.78},
                            {-0.36, 0.78},
                            {-0.36, 0.3},
                            {0.36, 0.3},
                            {0.36, 0.78},
                            {0.68, 0.78},
                            {0.68, 0.1},
                            {0.98, 0.1},
                            {0.98, -0.62},
                            {0.62, -0.62},
                            {0.62, -0.25},
                            {-0.62, -0.25},
                            {-0.62, -0.62}}},
            Halo.RECOVERY, new double[][][]{
                    {{-1, -.46}, {-.82, .1},
                            {-.56, .62},
                            {-.22, .94},
                            {-.34, .3},
                            {.02, .02},
                            {.38, .52},
                            {.7, .92},
                            {.98, .7},
                            {.72, .12},
                            {.34, -.76},
                            {-.08, -.38}}},
            Halo.RESOURCE, new double[][][]{
                    {{-1, -.18}, {-.82, .52},
                            {-.28, .52},
                            {-.28, .98},
                            {.08, .98},
                            {.08, .34},
                            {.44, .34},
                            {.44, .88},
                            {.82, .46},
                            {1, -.18},
                            {.44, -.7},
                            {.1, -.2},
                            {-.36, -.2},
                            {-.66, -.72}}},
            Halo.UTILITY, new double[][][]{
                    {{-1, -.82}, {-.74, -.16},
                            {-.26, .18},
                            {-.08, .62},
                            {.18, .22},
                            {.56, -.02},
                            {1, .96}, {.5, .32},
                            {.18, .04},
                            {.72, -.18},
                            {.12, -.76},
                            {-.36, -.32}}},
            Halo.CURSE, new double[][][]{
                    {{-1, -.65}, {-.72, .88},
                            {-.12, .32},
                            {-.48, .12},
                            {-.28, -.72}},
                    {{.05, .85}, {.42, .25},
                            {.72, .58},
                            {1, -.88},
                            {.36, -.2},
                            {.15, -.58}}}
    );

    private RuneTextureGenerator() {
    }

    // ===== Tiện ích lưới 16x16 =====
    private static int key(int x, int y) {
        return y * N + x;
    }

    private static int kx(int k) {
        return k % N;
    }

    private static int ky(int k) {
        return k / N;
    }

    private static boolean valid(int x, int y) {
        return x >= 0 && y >= 0 && x < N &&
                y < N;
    }

    /**
     * Math.round của JS: làm tròn nửa lên
     * phía +vô cùng.
     */
    private static long jsRound(double v) {
        return (long) Math.floor(v + 0.5);
    }

    private static Bounds bounds(
            Collection<Integer> s) {
        if (s.isEmpty())
            return new Bounds(7, 8, 7, 8);
        int l = Integer.MAX_VALUE, r =
                Integer.MIN_VALUE, t =
                Integer.MAX_VALUE, b =
                Integer.MIN_VALUE;
        for (int k : s) {
            l = Math.min(l, kx(k));
            r = Math.max(r, kx(k));
            t = Math.min(t, ky(k));
            b = Math.max(b, ky(k));
        }
        return new Bounds(l, r, t, b);
    }

    private static List<Integer> neighbors(
            int k) {
        int x = kx(k), y = ky(k);
        List<Integer> out = new ArrayList<>(4);
        if (valid(x - 1, y))
            out.add(key(x - 1, y));
        if (valid(x + 1, y))
            out.add(key(x + 1, y));
        if (valid(x, y - 1))
            out.add(key(x, y - 1));
        if (valid(x, y + 1))
            out.add(key(x, y + 1));
        return out;
    }

    private static List<Integer> components(
            Set<Integer> s) {
        LinkedHashSet<Integer> left =
                new LinkedHashSet<>(s);
        List<Integer> sizes = new ArrayList<>();
        while (!left.isEmpty()) {
            int k = left.iterator().next();
            left.remove(k);
            List<Integer> q = new ArrayList<>();
            q.add(k);
            for (int i = 0; i < q.size(); i++)
                for (int n : neighbors(
                        q.get(i)))
                    if (left.remove(n))
                        q.add(n);
            sizes.add(q.size());
        }
        return sizes;
    }

    private static List<int[]> squares(
            Set<Integer> s) {
        List<int[]> a = new ArrayList<>();
        for (int y = 0; y < 15; y++)
            for (int x = 0; x < 15; x++) {
                int[] q = {key(x, y),
                        key(x + 1, y),
                        key(x, y + 1),
                        key(x + 1, y + 1)};
                if (s.contains(q[0]) &&
                        s.contains(q[1]) &&
                        s.contains(q[2]) &&
                        s.contains(q[3]))
                    a.add(q);
            }
        return a;
    }

    // ===== rng(): FNV-style + xorshift
    // 13/17/5, giống HTML =====
    static DoubleSupplier rng(String str) {
        int[] h = {0x811C9DC5}; // 2166136261
        str.codePoints().forEach(cp -> h[0] =
                (h[0] ^ Character.toString(cp)
                        .charAt(0)) * 16777619);
        return () -> {
            h[0] ^= h[0] << 13;
            h[0] ^= h[0] >>> 17;
            h[0] ^= h[0] << 5;
            return (h[0] & 0xFFFFFFFFL) /
                    4294967296.0;
        };
    }

    // ===== glyph(): lật ngang trước, rồi
    // xoay 90° r lần =====
    private static int[][] glyph(char c,
                                 Transform t) {
        String[] rows = GLYPHS.get(c);
        int[][] a =
                new int[rows.length][rows[0].length()];
        for (int y = 0; y < a.length; y++)
            for (int x = 0; x < a[0].length;
                 x++)
                a[y][x] = rows[y].charAt(t.m() ?
                        a[0].length - 1 - x :
                        x) - '0';
        for (int n = 0; n < t.r(); n++) {
            int h = a.length, w = a[0].length;
            int[][] b = new int[w][h];
            for (int j = 0; j < w; j++)
                for (int i = 0; i < h; i++)
                    b[j][i] = a[h - 1 - i][j];
            a = b;
        }
        return a;
    }

    // ===== compose() =====
    private static Composed compose(
            String letters, List<Transform> ts,
            String arch, int variant) {
        LinkedHashSet<Integer> s =
                new LinkedHashSet<>();
        Map<Integer, Integer> origin =
                new HashMap<>();
        int[] clipped = {0};
        int[][] primary =
                glyph(letters.charAt(0),
                        ts.get(0));
        int ox = Math.floorDiv(
                16 - primary[0].length, 2) +
                ts.get(0).x(), oy =
                Math.floorDiv(
                        16 - primary.length,
                        2) + ts.get(0).y();
        for (int y = 0; y < primary.length; y++)
            for (int x = 0;
                 x < primary[0].length; x++)
                if (primary[y][x] == 1)
                    add(s, origin, clipped,
                            x + ox, y + oy, 1);
        LinkedHashSet<Integer> first =
                new LinkedHashSet<>(s);
        Bounds b = bounds(first);
        int cx = (int) jsRound(
                (b.l + b.r) / 2.0), cy =
                (int) jsRound(
                        (b.t + b.b) / 2.0);

        for (int i = 1; i < letters.length();
             i++) {
            int[][] a = glyph(letters.charAt(i),
                    ts.get(i));
            int w = a[0].length, h = a.length;
            int side = (variant % 2 == 0 ? 1 :
                    -1) * (i == 2 ? -1 : 1), x,
                    y;
            switch (arch) {
                case "spine" -> {
                    x = cx - w / 2 + side;
                    y = b.b + 1 + GAP;
                }
                case "totem" -> {
                    x = cx - w / 2;
                    y = side > 0 ?
                            b.b + 1 + GAP :
                            b.t - h - GAP;
                }
                case "branch" -> {
                    x = side > 0 ?
                            b.r + 1 + GAP :
                            b.l - w - GAP;
                    y = cy - h / 2 +
                            (variant % 3 - 1);
                }
                case "seal" -> {
                    x = cx - w / 2 + side * 2;
                    y = cy - h / 2;
                }
                case "cross" -> {
                    x = side > 0 ?
                            b.r + 1 + GAP :
                            b.l - w - GAP;
                    y = cy - h / 2;
                }
                default -> {
                    x = cx - w / 2 + side;
                    y = b.t - h - GAP;
                }
            }
            x += ts.get(i).x();
            y += ts.get(i).y();
            List<int[]> pts = new ArrayList<>();
            for (int j = 0; j < h; j++)
                for (int k = 0; k < w; k++)
                    if (a[j][k] == 1)
                        pts.add(new int[]{x + k,
                                y + j});
            int budget = (int) Math.max(3,
                    jsRound(pts.size() *
                            (FRAGMENT / 100.0) *
                            (i == 2 ? .5 : 1)));
            // Giữ một đoạn liền của glyph
            // phụ gần điểm tiếp xúc.
            List<int[]> anchors =
                    new ArrayList<>();
            for (int[] p : pts)
                if (valid(p[0], p[1]))
                    anchors.add(p);
            final int fcy = cy;
            anchors.sort((p, q) -> {
                int d = dist(p, first) -
                        dist(q, first);
                return d != 0 ? d :
                        Math.abs(p[1] - fcy) -
                                Math.abs(q[1] -
                                        fcy);
            });
            List<int[]> chosen =
                    new ArrayList<>();
            if (!anchors.isEmpty()) {
                chosen.add(anchors.remove(0));
                while (chosen.size() < budget &&
                        !anchors.isEmpty()) {
                    anchors.sort(
                            (p, q) -> Double.compare(
                                    rank(p,
                                            chosen,
                                            first,
                                            s),
                                    rank(q,
                                            chosen,
                                            first,
                                            s)));
                    int[] p = anchors.remove(0);
                    if (minDist(p, chosen) > 2)
                        break;
                    chosen.add(p);
                }
            }
            for (int[] p : chosen)
                add(s, origin, clipped, p[0],
                        p[1], 1 << i);
        }
        // Căn giữa toàn bộ, giữ origin.
        Bounds bb = bounds(s);
        int dx = Math.floorDiv(15 - bb.l - bb.r,
                2), dy =
                Math.floorDiv(15 - bb.t - bb.b,
                        2);
        LinkedHashSet<Integer> centered =
                new LinkedHashSet<>();
        Map<Integer, Integer> orig =
                new LinkedHashMap<>();
        for (int k : s) {
            int u = kx(k) + dx, v = ky(k) + dy;
            if (valid(u, v)) {
                int n = key(u, v);
                centered.add(n);
                orig.put(n, origin.get(k));
            }
        }
        return new Composed(centered, orig,
                clipped[0]);
    }

    private static void add(Set<Integer> s,
                            Map<Integer,
                                    Integer> origin,
                            int[] clipped,
                            int x, int y,
                            int bit) {
        if (!valid(x, y)) {
            clipped[0]++;
            return;
        }
        int k = key(x, y);
        s.add(k);
        origin.merge(k, bit, (p, q) -> p | q);
    }

    private static int dist(int[] p,
                            Set<Integer> first) {
        int min = Integer.MAX_VALUE;
        for (int k : first)
            min = Math.min(min,
                    Math.abs(p[0] - kx(k)) +
                            Math.abs(p[1] -
                                    ky(k)));
        return min;
    }

    private static int minDist(int[] p,
                               List<int[]> chosen) {
        int min = Integer.MAX_VALUE;
        for (int[] q : chosen)
            min = Math.min(min,
                    Math.abs(q[0] - p[0]) +
                            Math.abs(q[1] -
                                    p[1]));
        return min;
    }

    private static double rank(int[] p,
                               List<int[]> chosen,
                               Set<Integer> first,
                               Set<Integer> s) {
        return minDist(p, chosen) * 3 +
                dist(p, first) * .65 +
                (s.contains(key(p[0], p[1])) ?
                        2 : 0);
    }

    // ===== transformMarks(): trigger ->
    // condition -> target -> behavior, tối
    // đa 2 dấu =====
    private static Marked transformMarks(
            Composed v, String[] marks) {
        LinkedHashSet<Integer> s =
                new LinkedHashSet<>(v.s());
        Set<Integer> protectedMarks =
                new HashSet<>(), removed =
                new HashSet<>();
        List<String> applied =
                new ArrayList<>(), skipped =
                new ArrayList<>();
        for (String mode : marks) {
            if (mode.equals("none")) continue;
            if (applied.size() >= 2) {
                skipped.add(mode);
                continue;
            }
            Bounds b = bounds(s);
            int cx = (int) jsRound(
                    (b.l + b.r) / 2.0), cy =
                    (int) jsRound(
                            (b.t + b.b) / 2.0);
            LinkedHashSet<Integer> before =
                    new LinkedHashSet<>(s);
            List<Integer> added =
                    new ArrayList<>(), cut =
                    new ArrayList<>();
            final LinkedHashSet<Integer> cur =
                    s;
            MarkOps ops = new MarkOps(cur,
                    protectedMarks, removed,
                    added, cut, cx, cy);
            switch (mode) {
                case "critical", "high" -> {
                    List<Integer> top =
                            ops.row(b.t);
                    int x = kx(top.get(0)), y =
                            ky(top.get(0));
                    if (mode.equals("critical"))
                        ops.put(x, y - 1);
                    else if (ops.row(b.t)
                            .size() > 1)
                        ops.remove(ops.row(b.t)
                                .get(0));
                }
                case "room_clear",
                     "full_charge" -> {
                    boolean topSide =
                            mode.equals(
                                    "full_charge");
                    List<Integer> q =
                            ops.row(topSide ?
                                    b.t : b.b);
                    int x = kx(q.get(0)), y =
                            ky(q.get(0)), d =
                            topSide ? -1 : 1;
                    ops.put(x, y + d);
                    ops.put(x - 1, y + d);
                    ops.put(x + 1, y + d);
                }
                case "kill", "duration" -> {
                    List<Integer> q =
                            ops.row(b.b);
                    int x = kx(q.get(0)), y =
                            ky(q.get(0));
                    ops.put(x, y + 1);
                    if (mode.equals("duration"))
                        ops.put(x, y + 2);
                }
                case "low" -> {
                    List<Integer> q =
                            ops.row(b.b);
                    if (q.size() > 1)
                        ops.remove(q.get(0));
                    else if (cur.size() > 8 &&
                            neighbors(
                                    q.get(0)).stream()
                                    .filter(cur::contains)
                                    .count() <=
                                    1)
                        ops.remove(q.get(0));
                }
                case "area", "hit" -> {
                    for (int side : new int[]{
                            -1, 1}) {
                        int e = ops.end(side);
                        ops.put(kx(e) + side,
                                ky(e));
                    }
                }
                case "enemy" -> {
                    int e = ops.end(1);
                    ops.put(kx(e) + 1, ky(e));
                }
                case "self" -> {
                    List<Integer> opts =
                            new ArrayList<>();
                    for (int k : cur)
                        for (int n : neighbors(
                                k))
                            if (!cur.contains(
                                    n) &&
                                    !removed.contains(
                                            n))
                                opts.add(n);
                    final int fcx = cx, fcy =
                            cy;
                    opts.sort(
                            Comparator.comparingInt(
                                    k -> Math.abs(
                                            kx(k) -
                                                    fcx) +
                                            Math.abs(
                                                    ky(k) -
                                                            fcy)));
                    if (!opts.isEmpty())
                        ops.put(kx(opts.get(0)),
                                ky(opts.get(
                                        0)));
                }
                case "stacking", "periodic" -> {
                    List<List<Integer>> rows =
                            new ArrayList<>();
                    for (int y = 0; y < 16; y++)
                        rows.add(ops.row(y));
                    rows.sort(
                            (p, q) -> q.size() -
                                    p.size());
                    List<Integer> q =
                            rows.get(0);
                    if (q.size() >= 2) {
                        int y = ky(q.get(0)),
                                sign = y < cy ?
                                        -1 : 1;
                        for (int k : q.subList(
                                0, Math.min(3,
                                        q.size())))
                            ops.put(kx(k), y +
                                    sign * 2);
                    }
                }
                case "chance", "cooldown" -> {
                    List<Integer> q =
                            new ArrayList<>();
                    for (int k : cur)
                        if (!protectedMarks.contains(
                                k) && neighbors(
                                k).stream()
                                .filter(cur::contains)
                                .count() == 2)
                            q.add(k);
                    final int fcy = cy;
                    q.sort(Comparator.comparingInt(
                            k -> Math.abs(
                                    ky(k) -
                                            fcy)));
                    if (!q.isEmpty())
                        ops.remove(q.get(0));
                }
                default -> {
                }
            }
            if (!added.isEmpty() ||
                    !cut.isEmpty()) {
                protectedMarks.addAll(added);
                removed.addAll(cut);
                applied.add(mode);
            } else {
                s = before;
                skipped.add(mode);
            }
        }
        return new Marked(s, protectedMarks,
                removed, applied, skipped);
    }

    // ===== carve(): gọt khối 2x2 (balanced)
    // =====
    private static LinkedHashSet<Integer> carve(
            Composed v, Marked m) {
        LinkedHashSet<Integer> s =
                new LinkedHashSet<>(m.s());
        double ratio = switch (REFINE) {
            case "none" -> 0;
            case "strong" -> .18;
            default -> .10;
        };
        if (ratio == 0) return s;
        int limit = (int) Math.max(1,
                Math.floor(s.size() * ratio));
        for (int i = 0; i < limit; i++) {
            List<int[]> sq = squares(s);
            int old = sq.size();
            if (old == 0) break;
            int cc = components(s).size();
            Integer best = null;
            int score = 0;
            LinkedHashSet<Integer> cand =
                    new LinkedHashSet<>();
            for (int[] q : sq)
                for (int k : q) cand.add(k);
            for (int k : cand) {
                if (m.protectedMarks()
                        .contains(k) ||
                        v.origin()
                                .getOrDefault(k,
                                        0) == 1)
                    continue;
                LinkedHashSet<Integer> trial =
                        new LinkedHashSet<>(s);
                trial.remove(k);
                if (components(trial).size() >
                        cc) continue;
                int gain = old -
                        squares(trial).size();
                if (gain > score) {
                    best = k;
                    score = gain;
                }
            }
            if (best == null) break;
            s.remove(best);
        }
        return s;
    }

    // ===== evaluate(): công thức chấm điểm
    // của HTML =====
    private static Quality evaluate(
            LinkedHashSet<Integer> s,
            Composed v, Marked m) {
        Bounds b = bounds(s);
        int w = b.r - b.l + 1, h =
                b.b - b.t + 1;
        double d = s.size() / (double) (w * h),
                ax = 0, ay = 0;
        int n = s.size();
        for (int k : s) {
            ax = ax + kx(k) / (double) n;
            ay = ay + ky(k) / (double) n;
        }
        List<Integer> cc = components(s);
        long isolated =
                cc.stream().filter(q -> q == 1)
                        .count();
        int primary = 0, primaryKept = 0,
                distinct = 0;
        for (Map.Entry<Integer, Integer> e :
                v.origin()
                .entrySet()) {
            int bits = e.getValue();
            if ((bits & 1) != 0) {
                primary++;
                if (s.contains(e.getKey()))
                    primaryKept++;
            }
            if ((bits & 6) != 0 &&
                    s.contains(e.getKey()) &&
                    (bits & 1) == 0) distinct++;
        }
        double retained = primaryKept /
                (double) Math.max(1, primary);
        double balance = Math.max(0, 1 -
                (Math.abs(ax - 7.5) +
                        Math.abs(ay - 7.5)) /
                        6);
        double shape = Math.max(0, 1 -
                (Math.max(0, w - 10) +
                        Math.max(0, h - 11)) /
                        7.0);
        double space = Math.max(0,
                1 - Math.abs(d - .37) * 2.5);
        double marks = m.applied().size() /
                (double) Math.max(1,
                        m.applied().size() +
                                m.skipped()
                                        .size());
        if (m.applied().isEmpty() &&
                m.skipped().isEmpty())
            marks = 1;
        int blocks = squares(s).size();
        double score =
                30 * shape + 20 * balance +
                        20 * space +
                        15 * retained +
                        10 * marks + 5 *
                        Math.min(1,
                                distinct / 4.0)
                        - Math.min(18,
                        blocks * 2 +
                                isolated * 1.3 +
                                Math.max(0,
                                        cc.size() -
                                                4) *
                                        2);
        return new Quality((int) jsRound(
                Math.max(0,
                        Math.min(100, score))),
                (int) jsRound(d * 100), blocks,
                (int) jsRound(retained * 100),
                distinct, cc.size(), w, h);
    }

    private static Sculpt sculpt(
            RuneVisualSpec spec,
            List<Transform> ts, int variant) {
        String[] marks = {spec.mode().trigger,
                spec.mode().condition,
                spec.mode().target,
                spec.mode().behavior};
        Composed v = compose(spec.letters(), ts,
                spec.mode().archetype, variant);
        Marked m = transformMarks(v, marks);
        LinkedHashSet<Integer> core =
                carve(v, m);
        Quality q = evaluate(core, v, m);
        StringBuilder id = new StringBuilder();
        new TreeSet<>(core).forEach(
                k -> id.append(
                        id.length() == 0 ? "" :
                                ",").append(k));
        return new Sculpt(v, m, core, q, ts,
                variant, id.toString());
    }

    /**
     * generate(true) + chọn mẫu đầu như
     * generateSemantic(). Không có ứng viên
     * hợp lệ -> báo lỗi, không giả vờ.
     */
    public static Result generate(
            RuneVisualSpec spec) {
        String coreJson = "{\"archetype\":\"" +
                spec.mode().archetype +
                "\",\"fragment\":" + FRAGMENT
                + ",\"trigger\":\"" +
                spec.mode().trigger +
                "\",\"condition\":\"" +
                spec.mode().condition
                + "\",\"target\":\"" +
                spec.mode().target +
                "\",\"behavior\":\"" +
                spec.mode().behavior + "\"}";
        DoubleSupplier rand =
                rng(spec.seed() + "|" +
                        spec.letters() + "|" +
                        spec.mode().layout +
                        "|" + GAP + "|" +
                        coreJson + "|" +
                        REFINE);
        Set<String> seen = new HashSet<>();
        List<Sculpt> pool = new ArrayList<>();
        for (int j = 0; j < CANDIDATES; j++) {
            List<Transform> ts =
                    new ArrayList<>(3);
            for (int i = 0; i < 3; i++) {
                int r = i == 0 ?
                        (rand.getAsDouble() <
                                .8 ? 0 : 2) :
                        (int) Math.floor(
                                rand.getAsDouble() *
                                        4);
                boolean m = i == 0 ?
                        rand.getAsDouble() <
                                .12 :
                        rand.getAsDouble() < .4;
                int y = i == 0 ? 0 :
                        (int) Math.floor(
                                rand.getAsDouble() *
                                        3) - 1;
                ts.add(new Transform(r, m, 0,
                        y));
            }
            Sculpt sc = sculpt(spec, ts, j % 6);
            if (sc.v().clipped() > 0 ||
                    seen.contains(sc.id()) ||
                    sc.core().size() < 5 ||
                    !sc.m().skipped().isEmpty())
                continue;
            seen.add(sc.id());
            pool.add(sc);
        }
        pool.sort((a, b) ->
                a.q().score() != b.q().score() ?
                        b.q().score() -
                                a.q().score() :
                        a.id().compareTo(
                                b.id()));
        if (pool.isEmpty())
            throw new IllegalStateException(
                    "Rune '" + spec.id() +
                            "': không có mẫu " +
                            "hợp lệ giữ đủ " +
                            "dấu (" +
                            spec.mode() + ")");
        Sculpt best = pool.get(0);
        Set<Integer> aura =
                aura(spec.halo(), best.core());
        return new Result(spec,
                Collections.unmodifiableSet(
                        best.core()), aura,
                best.variant(),
                List.copyOf(best.ts()),
                List.copyOf(best.m().applied()),
                List.copyOf(best.m().skipped()),
                best.q(), best.v().clipped(),
                seen.size());
    }

    // ===== Halo: sharpenPolygon() + aura()
    // =====
    private static double[][] sharpenPolygon(
            double[][] poly) {
        double f =
                .28 * (1 - SHARPNESS / 100.0);
        double[][] out =
                new double[poly.length * 5][2];
        for (int i = 0; i < poly.length; i++) {
            double[] p = poly[i], a =
                    poly[(i + poly.length - 1) %
                            poly.length], b =
                    poly[(i + 1) % poly.length];
            double[] A =
                    {p[0] + (a[0] - p[0]) * f,
                            p[1] + (a[1] -
                                    p[1]) * f};
            double[] B =
                    {p[0] + (b[0] - p[0]) * f,
                            p[1] + (b[1] -
                                    p[1]) * f};
            for (int k = 0; k <= 4; k++) {
                double t = k / 4.0;
                for (int j = 0; j < 2; j++)
                    out[i * 5 + k][j] =
                            Math.pow(1 - t, 2) *
                                    A[j] +
                                    2 * t * (1 -
                                            t) *
                                            p[j] +
                                    t * t *
                                            B[j];
            }
        }
        return out;
    }

    private static boolean inside(double x,
                                  double y,
                                  double[][] p) {
        boolean b = false;
        for (int i = 0, j = p.length - 1;
             i < p.length; j = i++)
            if ((p[i][1] > y) !=
                    (p[j][1] > y) && x <
                    (p[j][0] - p[i][0]) *
                            (y - p[i][1]) /
                            (p[j][1] -
                                    p[i][1]) +
                            p[i][0]) b = !b;
        return b;
    }

    private static Set<Integer> aura(Halo mode,
                                     Set<Integer> core) {
        Set<Integer> s = new LinkedHashSet<>();
        double step = 2 * Math.PI / SEGMENTS;
        boolean[] blocked =
                new boolean[SIZE * SIZE];
        List<double[][]> shape =
                new ArrayList<>();
        for (double[][] p : POLYS.get(mode))
            shape.add(sharpenPolygon(p));
        for (int k : core) {
            int x = kx(k), y = ky(k);
            for (int j = y * 4 - CLEARANCE;
                 j < y * 4 + 4 + CLEARANCE; j++)
                for (int i = x * 4 - CLEARANCE;
                     i < x * 4 + 4 + CLEARANCE;
                     i++)
                    if (i >= 0 && j >= 0 &&
                            i < SIZE &&
                            j < SIZE)
                        blocked[j * SIZE + i] =
                                true;
        }
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                if (blocked[y * SIZE + x])
                    continue;
                double dx = x + .5 - 32, dy =
                        y + .5 - 32, a =
                        Math.atan2(dx, -dy) -
                                ROTATION *
                                        Math.PI /
                                        180;
                long index = jsRound(a / step);
                int sector =
                        Math.floorMod(
                                index,
                                SEGMENTS);
                double z = a - index * step, d =
                        Math.hypot(dx, dy);
                // Chỉ Curse có lệch cố định.
                double offset =
                        mode == Halo.CURSE ?
                                new double[]{0,
                                        .12,
                                        -.16,
                                        .08,
                                        -.1}[
                                        sector %
                                                5] :
                                0;
                double radial =
                        mode == Halo.CURSE ?
                                new double[]{0,
                                        .65,
                                        -.75,
                                        .36,
                                        -.45}[
                                        sector %
                                                5] :
                                0;
                double u = z / (step * .49 *
                        (1 - FRAGMENTATION /
                                100.0)) +
                        offset;
                double v =
                        (d - RADIUS - radial +
                                CURVATURE *
                                        .035 *
                                        u * u) /
                                THICKNESS;
                if (Math.abs(u) > 1.1) continue;
                boolean hit = DETAIL &&
                        Math.abs(u) < .11 &&
                        v > 1.12 && v < 1.43;
                for (double[][] p : shape)
                    if (hit ||
                            inside(u, v, p)) {
                        hit = true;
                        break;
                    }
                if (hit) s.add(y * SIZE + x);
            }
        return s;
    }

    // ===== draw(): Halo 1x1 alpha 0.5
    // trước, Core 4x4 đè lên, không khử răng
    // cưa =====
    public static Layers draw(Result r) {
        BufferedImage core =
                new BufferedImage(SIZE, SIZE,
                        BufferedImage.TYPE_INT_ARGB);
        BufferedImage aura =
                new BufferedImage(SIZE, SIZE,
                        BufferedImage.TYPE_INT_ARGB);
        BufferedImage all =
                new BufferedImage(SIZE, SIZE,
                        BufferedImage.TYPE_INT_ARGB);
        int haloArgb =
                (int) jsRound(OPACITY * 255) <<
                        24 | HALO_COLOR;
        for (int k : r.aura()) {
            aura.setRGB(k % SIZE, k / SIZE,
                    haloArgb);
            all.setRGB(k % SIZE, k / SIZE,
                    haloArgb);
        }
        for (int k : r.core())
            for (int j = 0; j < SCALE; j++)
                for (int i = 0; i < SCALE;
                     i++) {
                    int x = kx(k) * SCALE + i,
                            y = ky(k) * SCALE +
                                    j;
                    core.setRGB(x, y,
                            0xFF000000 |
                                    CORE_COLOR);
                    all.setRGB(x, y,
                            0xFF000000 |
                                    CORE_COLOR);
                }
        return new Layers(core, aura, all);
    }

    /**
     * Lớp nền Halo dùng chung cho cả nhóm:
     * tính với Core rỗng (mất khe
     * coreClearance 1px, người dùng đã chấp
     * nhận).
     */
    public static BufferedImage drawSharedHalo(
            Halo halo) {
        BufferedImage img =
                new BufferedImage(SIZE, SIZE,
                        BufferedImage.TYPE_INT_ARGB);
        int argb =
                (int) jsRound(OPACITY * 255) <<
                        24 | HALO_COLOR;
        for (int k : aura(halo, Set.of()))
            img.setRGB(k % SIZE, k / SIZE,
                    argb);
        return img;
    }

    /**
     * Các giá trị preset dùng cho manifest.
     */
    static Map<String, Object> presetInfo() {
        Map<String, Object> m =
                new LinkedHashMap<>();
        m.put("size", SIZE);
        m.put("corePixelScale", SCALE);
        m.put("haloPixelScale", 1);
        m.put("segments", SEGMENTS);
        m.put("radius", RADIUS);
        m.put("thickness", THICKNESS);
        m.put("sharpness", SHARPNESS);
        m.put("curvature", CURVATURE);
        m.put("fragmentation", FRAGMENTATION);
        m.put("coreClearance", CLEARANCE);
        m.put("rotation", ROTATION);
        m.put("opacity", OPACITY);
        m.put("detail", DETAIL);
        m.put("haloColor",
                String.format("#%06x",
                        HALO_COLOR));
        m.put("coreColor",
                String.format("#%06x",
                        CORE_COLOR));
        m.put("fragment", FRAGMENT);
        m.put("gap", GAP);
        m.put("refine", REFINE);
        return m;
    }

    // ===== Kiểu dữ liệu =====
    public record Transform(int r, boolean m,
                            int x, int y) {
    }

    public record Quality(int score,
                          int density,
                          int blocks,
                          int retained,
                          int distinct,
                          int components, int w,
                          int h) {
    }

    /**
     * Kết quả cuối: Core (key y*16+x), Halo
     * (key y*64+x) và thông tin cho manifest.
     */
    public record Result(RuneVisualSpec spec,
                         Set<Integer> core,
                         Set<Integer> aura,
                         int variant,
                         List<Transform> transforms,
                         List<String> appliedMarks,
                         List<String> skippedMarks,
                         Quality quality,
                         int clipped,
                         int candidates) {
    }

    public record Layers(BufferedImage core,
                         BufferedImage aura,
                         BufferedImage combined) {
    }

    private record Composed(
            LinkedHashSet<Integer> s,
            Map<Integer, Integer> origin,
            int clipped) {
    }

    private record Marked(
            LinkedHashSet<Integer> s,
            Set<Integer> protectedMarks,
            Set<Integer> removed,
            List<String> applied,
            List<String> skipped) {
    }

    private record Sculpt(Composed v, Marked m,
                          LinkedHashSet<Integer> core,
                          Quality q,
                          List<Transform> ts,
                          int variant,
                          String id) {
    }

    private record Bounds(int l, int r, int t,
                          int b) {
    }

    /**
     * putMark/removeMark/row/end của HTML,
     * đóng gói trên tập pixel hiện tại.
     */
    private record MarkOps(
            LinkedHashSet<Integer> s,
            Set<Integer> protectedMarks,
            Set<Integer> removed,
            List<Integer> added,
            List<Integer> cut, int cx, int cy) {
        void put(int x, int y) {
            if (valid(x, y) &&
                    !s.contains(key(x, y)) &&
                    x >= 2 && x <= 13 &&
                    y >= 2 && y <= 13) {
                s.add(key(x, y));
                added.add(key(x, y));
            }
        }

        void remove(int k) {
            if (s.contains(k) &&
                    !protectedMarks.contains(
                            k) &&
                    !removed.contains(k)) {
                s.remove(k);
                cut.add(k);
            }
        }

        List<Integer> row(int y) {
            List<Integer> r = new ArrayList<>();
            for (int k : s)
                if (ky(k) == y) r.add(k);
            r.sort(Comparator.comparingInt(
                    k -> Math.abs(kx(k) - cx)));
            return r;
        }

        int end(int side) {
            List<Integer> q =
                    new ArrayList<>(s);
            q.sort((a, b) -> {
                int d = side * (kx(b) - kx(a));
                return d != 0 ? d :
                        Math.abs(ky(a) - cy) -
                                Math.abs(ky(b) -
                                        cy);
            });
            return q.get(0);
        }
    }
}
