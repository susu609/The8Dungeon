package net.susu609.the8dungeon.dungeon;

import net.susu609.the8dungeon.world.WorldRandom;

/**
 * Cobblestone obstacles (1.5 blocks tall) inside 1x1 combat rooms.
 * <p>
 * Patterns are data: rectangles {x, z, w, d} in LOCAL room coordinates
 * (0 and 15 are walls, interior is 1..14, doors are at 7..8 in the middle
 * of every side). Each room picks a pattern from its tier, then a random
 * rotation and mirror by seed. All patterns are symmetric with respect to
 * the door positions, so rotation/mirror keeps the rules valid.
 * <p>
 * Pure Java (no Minecraft classes) so {@link #check} can run without a game.
 */
public final class RoomObstacles {

    public static final int SIZE = RoomPreset.CELL;   // 16
    static final int DOOR_CLEAR = 3;                    // free blocks in front of a door
    static final int MIN_PATH = 2;                      // narrowest walkable gap

    // 01 - Four pillars (easy, ~8%).
    static final int[][] PILLARS = {
            {4, 4, 2, 2}, {10, 4, 2, 2}, {4, 10, 2, 2}, {10, 10, 2, 2}};
    // 02 - Staggered walls, pinwheel (~12%).
    static final int[][] STAGGERED = {
            {3, 4, 6, 1}, {11, 3, 1, 6}, {7, 11, 6, 1}, {4, 7, 1, 6}};
    // 06 - Ruins, asymmetric (~12%).
    static final int[][] RUINS = {
            {3, 3, 3, 1}, {3, 4, 1, 2},          // broken corner (L)
            {9, 4, 2, 2},                          // block
            {12, 3, 3, 1},                         // wall stub on the east wall
            {7, 7, 2, 1}, {8, 8, 1, 2},            // rubble near the center
            {11, 10, 1, 3},                        // east wall piece
            {4, 11, 4, 1}};                        // south wall piece
    static final int[][][] ALL = {PILLARS, STAGGERED, RUINS};

    private RoomObstacles() {
    }

    /**
     * Obstacle mask [x][z] for a room, or null when the room gets none.
     * Only NORMAL 1x1 rooms. tier 0 = pillars; tier 1-2 = staggered or ruins
     * (patterns 04/05 for 18% are not done yet).
     */
    public static boolean[][] plan(WorldRandom world, DungeonLayout.Room room, DungeonLayout.Role role, int tier) {
        if (role != DungeonLayout.Role.NORMAL || room.cellsX() != 1 || room.cellsZ() != 1) return null;
        WorldRandom r = world.fork("obstacles").at(room.cx(), room.cz());
        int[][] pattern = tier == 0 ? PILLARS : (r.nextInt(2) == 0 ? STAGGERED : RUINS);
        return mask(pattern, r.nextInt(4), r.nextInt(2) == 1);
    }

    static boolean[][] mask(int[][] pattern, int turns, boolean mirror) {
        boolean[][] m = new boolean[SIZE][SIZE];
        for (int[] b : pattern) {
            for (int x = b[0]; x < b[0] + b[2]; x++) {
                for (int z = b[1]; z < b[1] + b[3]; z++) {
                    int px = mirror ? SIZE - 1 - x : x, pz = z;
                    for (int t = 0; t < turns; t++) {          // rotate 90° around the room center
                        int tmp = px;
                        px = SIZE - 1 - pz;
                        pz = tmp;
                    }
                    m[px][pz] = true;
                }
            }
        }
        return m;
    }

    /**
     * Picks 2-4 pot cells hugging walls,
     * corners or obstacles, and marks them
     * in the mask
     * (a pot is solid, so mobs and later
     * pots treat it as an obstacle). A cell
     * is kept only if
     * {@link #check} still passes, so pots
     * never block doors or narrow a path
     * below 2 blocks.
     * Corners (2+ solid neighbours) are
     * listed twice, so they are picked more
     * often.
     */
    public static java.util.List<int[]> pots(
            WorldRandom r, boolean[][] mask) {
        java.util.List<int[]> candidates =
                new java.util.ArrayList<>();
        for (int x = 1; x < SIZE - 1; x++)
            for (int z = 1; z < SIZE - 1; z++) {
                if (mask[x][z]) continue;
                int solid =
                        solid(mask, x + 1, z) +
                                solid(mask,
                                        x - 1,
                                        z) +
                                solid(mask, x,
                                        z + 1) +
                                solid(mask, x,
                                        z - 1);
                for (int i = 0;
                     i < Math.min(solid, 2);
                     i++)
                    candidates.add(
                            new int[]{x, z});
            }
        java.util.List<int[]> out =
                new java.util.ArrayList<>();
        int want = r.nextRange(2, 4);
        while (out.size() < want &&
                !candidates.isEmpty()) {
            int[] c = candidates.remove(
                    r.nextInt(
                            candidates.size()));
            if (mask[c[0]][c[1]])
                continue;                  //
            // duplicate corner entry already
            // used
            mask[c[0]][c[1]] = true;
            if (check(mask) == null) out.add(c);
            else mask[c[0]][c[1]] = false;
        }
        return out;
    }

    private static int solid(boolean[][] mask,
                             int x, int z) {
        return x <= 0 || z <= 0 ||
                x >= SIZE - 1 ||
                z >= SIZE - 1 || mask[x][z] ?
                1 : 0;
    }

    public static boolean blocked(boolean[][] mask, int lx, int lz) {
        return mask != null && lx >= 0 && lz >= 0 && lx < SIZE && lz < SIZE && mask[lx][lz];
    }

    public static final int SHORT_GRASS = 0,
            TALL_GRASS = 1, BROWN_MUSHROOM = 2,
            RED_MUSHROOM = 3;
    /**
     * Plant layouts: 01 along walls, 02 at
     * obstacle feet, 03 damp ruins, 04
     * abandoned room.
     */
    static final int WALLS = 0, OBSTACLE_FEET =
            1, DAMP = 2, ABANDONED = 3;

    // ---------- Vegetation (decoration
    // only; plants never block movement)
    // ----------
    /**
     * Weights per kind {short, tall, brown,
     * red}; DEFAULT is the 50/20/25/5 spec.
     */
    static final int[] DEFAULT_WEIGHTS =
            {50, 20, 25, 5};
    static final int[] DAMP_WEIGHTS =
            {25, 10, 55, 10};
            // mushroom clusters
    static final int[] ABANDONED_WEIGHTS =
            {60, 25, 12, 3};   // grass patches

    /**
     * Design rules; returns null when OK, else the first broken rule.
     * 1. Nothing on walls or in the 3-block zone in front of each door (door width 2, +1 margin each side).
     * 2. Coverage 8-18% of the interior.
     * 3. Every free cell lies inside a 2x2 free square (no 1-wide gaps or pockets),
     *    and all those 2x2 squares are connected, so mobs cannot get stuck.
     */
    static String check(boolean[][] m) {
        int in = SIZE - 2, used = 0;
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                if (!m[x][z]) continue;
                used++;
                if (x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1) return "on wall " + x + "," + z;
                if (inDoorZone(x, z))
                    return "door zone " + x + "," + z;
            }
        double pct = used * 100.0 / (in * in);
        if (pct < 8 || pct > 18) return "coverage " + pct + "%";

        // 2x2 squares with top-left (x, z) fully free and inside the interior.
        int n = in - 1;
        boolean[][] sq = new boolean[SIZE][SIZE], seen = new boolean[SIZE][SIZE];
        int sx = -1, sz = -1;
        for (int x = 1; x <= n; x++)
            for (int z = 1; z <= n; z++)
                if (!m[x][z] && !m[x + 1][z] && !m[x][z + 1] && !m[x + 1][z + 1]) {
                    sq[x][z] = true;
                    sx = x;
                    sz = z;
                }
        if (sx < 0) return "no free square";
        int[] stack = new int[SIZE * SIZE];
        int top = 0;
        stack[top++] = sx * SIZE + sz;
        seen[sx][sz] = true;
        boolean[][] covered = new boolean[SIZE][SIZE];
        while (top > 0) {
            int v = stack[--top], x = v / SIZE, z = v % SIZE;
            covered[x][z] = covered[x + 1][z] = covered[x][z + 1] = covered[x + 1][z + 1] = true;
            int[][] nb = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
            for (int[] p : nb)
                if (p[0] >= 1 && p[1] >= 1 && p[0] <= n && p[1] <= n && sq[p[0]][p[1]] && !seen[p[0]][p[1]]) {
                    seen[p[0]][p[1]] = true;
                    stack[top++] = p[0] * SIZE + p[1];
                }
        }
        for (int x = 1; x <= in; x++)
            for (int z = 1; z <= in; z++)
                if (!m[x][z] && !covered[x][z]) return "narrow or cut off " + x + "," + z;
        return null;
    }

    /**
     * Door gap (7..8) plus 1 on each side,
     * DOOR_CLEAR blocks deep, on all four
     * sides.
     */
    static boolean inDoorZone(int x, int z) {
        boolean midX = x >= 6 && x <= 9, midZ =
                z >= 6 && z <= 9;
        return (midZ && (x <= DOOR_CLEAR ||
                x >= SIZE - 1 - DOOR_CLEAR))
                || (midX && (z <= DOOR_CLEAR ||
                z >= SIZE - 1 - DOOR_CLEAR));
    }

    /**
     * Plants as {x, z, kind}, in clusters of
     * 2-5 cells, 10-19 cells total (5-10% of
     * the 196 interior cells).
     * Never on an obstacle or pot (mask), a
     * door zone, a reserved cell (mob spots)
     * or the 2x2 room
     * center (pedestal, player spawn). Call
     * AFTER obstacles, pots and mobs are
     * planned.
     */
    public static java.util.List<int[]> vegetation(
            WorldRandom r, boolean[][] mask,
            java.util.List<int[]> reserved) {
        boolean hasObstacles = false;
        boolean[][] free =
                new boolean[SIZE][SIZE];
        for (int x = 1; x < SIZE - 1; x++)
            for (int z = 1; z < SIZE - 1; z++) {
                hasObstacles |= mask[x][z];
                boolean center =
                        x >= 7 && x <= 8 &&
                                z >= 7 &&
                                z <= 8;
                free[x][z] = !mask[x][z] &&
                        !inDoorZone(x, z) &&
                        !center;
            }
        for (int[] c : reserved)
            free[c[0]][c[1]] = false;
        int[] layouts = hasObstacles ?
                new int[]{WALLS, OBSTACLE_FEET,
                        DAMP, ABANDONED} :
                new int[]{WALLS, DAMP,
                        ABANDONED};
        return vegetation(r, mask, free,
                layouts[r.nextInt(
                        layouts.length)]);
    }

    static java.util.List<int[]> vegetation(
            WorldRandom r, boolean[][] mask,
            boolean[][] free, int layout) {
        int[] weights =
                layout == DAMP ? DAMP_WEIGHTS :
                        layout == ABANDONED ?
                                ABANDONED_WEIGHTS :
                                DEFAULT_WEIGHTS;
        java.util.List<int[]> out =
                new java.util.ArrayList<>();
        boolean[][] taken =
                new boolean[SIZE][SIZE];
        int target = r.nextRange(10,
                18);              // a last
        // cluster of 2 may end at 19
        for (int guard = 0;
             out.size() < target && guard < 200;
             guard++) {
            java.util.List<int[]> seeds =
                    new java.util.ArrayList<>();
            for (int x = 1; x < SIZE - 1; x++)
                for (int z = 1; z < SIZE - 1;
                     z++)
                    if (free[x][z] &&
                            !taken[x][z] &&
                            seedOk(mask, x, z,
                                    layout))
                        seeds.add(new int[]{x,
                                z});
            if (seeds.isEmpty()) break;
            int size = Math.max(2,
                    Math.min(r.nextRange(2, 5),
                            target -
                                    out.size()));
            java.util.List<int[]> cluster =
                    new java.util.ArrayList<>();
            cluster.add(seeds.get(
                    r.nextInt(seeds.size())));
            taken[cluster.get(
                    0)[0]][cluster.get(0)[1]] =
                    true;
            while (cluster.size() < size) {
                java.util.List<int[]> frontier =
                        new java.util.ArrayList<>();
                for (int[] c : cluster)
                    for (int[] d : new int[][]{
                            {1, 0}, {-1, 0},
                            {0, 1}, {0, -1}}) {
                        int x = c[0] + d[0], z =
                                c[1] + d[1];
                        if (free[x][z] &&
                                !taken[x][z] &&
                                (layout !=
                                        WALLS ||
                                        wallDistance(
                                                x,
                                                z) <=
                                                3))
                            frontier.add(
                                    new int[]{x,
                                            z});
                    }
                if (frontier.isEmpty()) break;
                int[] next = frontier.get(
                        r.nextInt(
                                frontier.size()));
                taken[next[0]][next[1]] = true;
                cluster.add(next);
            }
            if (cluster.size() < 2)
                continue;     // lone cell:
            // stays taken (so it is not
            // retried) but unplanted
            for (int[] c : cluster)
                out.add(new int[]{c[0], c[1],
                        pick(r, weights)});
        }
        return out;
    }

    private static boolean seedOk(
            boolean[][] mask, int x, int z,
            int layout) {
        boolean wall = wallDistance(x, z) == 1;
        boolean obstacle = mask[x + 1][z] ||
                mask[x - 1][z] ||
                mask[x][z + 1] ||
                mask[x][z - 1];
        return switch (layout) {
            case WALLS -> wall;
            case OBSTACLE_FEET -> obstacle;
            case DAMP -> wall || obstacle;
            default -> true;
        };
    }

    /**
     * 1 = touching the wall.
     */
    private static int wallDistance(int x,
                                    int z) {
        return Math.min(Math.min(x, z),
                Math.min(SIZE - 1 - x,
                        SIZE - 1 - z));
    }

    private static int pick(WorldRandom r,
                            int[] weights) {
        int total = 0;
        for (int w : weights) total += w;
        int roll = r.nextInt(total);
        for (int i = 0; i < weights.length;
             i++) {
            roll -= weights[i];
            if (roll < 0) return i;
        }
        return 0;
    }
}
