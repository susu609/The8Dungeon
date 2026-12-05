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
                boolean midX = x >= 6 && x <= 9, midZ = z >= 6 && z <= 9;
                if ((midZ && (x <= DOOR_CLEAR || x >= SIZE - 1 - DOOR_CLEAR))
                        || (midX && (z <= DOOR_CLEAR || z >= SIZE - 1 - DOOR_CLEAR)))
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
}
