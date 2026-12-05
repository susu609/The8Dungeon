package net.susu609.the8dungeon.dungeon;

/**
 * Plain-Java check of every obstacle pattern in all 8 rotations/mirrors.
 * Run: sh tools/room-obstacles/check.sh
 */
public final class ObstacleCheck {
    public static void main(String[] args) {
        String[] names = {"01 pillars", "02 staggered", "06 ruins"};
        int fail = 0;
        for (int p = 0; p < RoomObstacles.ALL.length; p++)
            for (int t = 0; t < 4; t++)
                for (int mi = 0; mi < 2; mi++) {
                    boolean[][] m = RoomObstacles.mask(RoomObstacles.ALL[p], t, mi == 1);
                    String err = RoomObstacles.check(m);
                    if (err != null) { fail++; System.out.println("FAIL " + names[p] + " t" + t + " m" + mi + ": " + err); }
                }
        // Pots: 200 seeds x 3 patterns x 8 orientations; rules must still hold, at least 2 pots each.
        int potRooms = 0, potTotal = 0;
        for (long seed = 0; seed < 200; seed++)
            for (int p = 0; p < RoomObstacles.ALL.length; p++)
                for (int t = 0; t < 8; t++) {
                    boolean[][] m = RoomObstacles.mask(RoomObstacles.ALL[p], t % 4, t >= 4);
                    java.util.List<int[]> pots = RoomObstacles.pots(new net.susu609.the8dungeon.world.WorldRandom(seed), m);
                    String err = RoomObstacles.check(m);
                    if (err != null || pots.size() < 2) {
                        fail++;
                        System.out.println("FAIL pots " + names[p] + " seed " + seed + ": " + err + " count " + pots.size());
                    }
                    potRooms++;
                    potTotal += pots.size();
                }
        System.out.printf("pots: %d rooms, avg %.2f pots%n", potRooms, potTotal / (double) potRooms);
        // Vegetation: every room (with obstacles+pots, and empty rooms), 200 seeds.
        int[] kinds = new int[4];
        int vegRooms = 0, vegCells = 0;
        for (long seed = 0; seed < 200; seed++)
            for (int p = -1; p < RoomObstacles.ALL.length; p++)
                for (int t = 0; t < 8; t++) {
                    net.susu609.the8dungeon.world.WorldRandom r = new net.susu609.the8dungeon.world.WorldRandom(seed * 31 + t);
                    boolean[][] m = p < 0 ? new boolean[16][16] : RoomObstacles.mask(RoomObstacles.ALL[p], t % 4, t >= 4);
                    if (p >= 0) RoomObstacles.pots(r, m);
                    java.util.List<int[]> mobs = java.util.List.of(new int[]{3, 3}, new int[]{12, 5}, new int[]{6, 12});
                    java.util.List<int[]> veg = RoomObstacles.vegetation(r, m, mobs);
                    boolean[][] v = new boolean[16][16];
                    for (int[] c : veg) v[c[0]][c[1]] = true;
                    String err = null;
                    if (veg.size() < 10 || veg.size() > 19) err = "cells " + veg.size();
                    for (int[] c : veg) {
                        if (m[c[0]][c[1]]) err = "on obstacle/pot";
                        if (RoomObstacles.inDoorZone(c[0], c[1])) err = "door zone";
                        for (int[] mob : mobs) if (mob[0] == c[0] && mob[1] == c[1]) err = "on mob spot";
                        if (c[0] < 1 || c[1] < 1 || c[0] > 14 || c[1] > 14) err = "on wall";
                        if (!(v[c[0] + 1][c[1]] || v[c[0] - 1][c[1]] || v[c[0]][c[1] + 1] || v[c[0]][c[1] - 1])) err = "lone plant";
                        kinds[c[2]]++;
                    }
                    if (err != null) { fail++; System.out.println("FAIL vegetation p" + p + " seed " + seed + ": " + err); }
                    vegRooms++;
                    vegCells += veg.size();
                }
        System.out.printf("vegetation: %d rooms, avg %.1f cells (%.1f%%), short/tall/brown/red = %.0f/%.0f/%.0f/%.0f%%%n",
                vegRooms, vegCells / (double) vegRooms, vegCells * 100.0 / vegRooms / 196,
                kinds[0] * 100.0 / vegCells, kinds[1] * 100.0 / vegCells, kinds[2] * 100.0 / vegCells, kinds[3] * 100.0 / vegCells);
        // Spec ratio on the default weights alone.
        int[] def = new int[4];
        net.susu609.the8dungeon.world.WorldRandom dr = new net.susu609.the8dungeon.world.WorldRandom(1);
        boolean[][] all = new boolean[16][16];
        for (int i = 0; i < 2000; i++) {
            boolean[][] free = new boolean[16][16];
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) free[x][z] = true;
            for (int[] c : RoomObstacles.vegetation(dr, all, free, RoomObstacles.WALLS)) def[c[2]]++;
        }
        int dt = def[0] + def[1] + def[2] + def[3];
        System.out.printf("default weights: %.1f/%.1f/%.1f/%.1f%% (spec 50/20/25/5)%n",
                def[0] * 100.0 / dt, def[1] * 100.0 / dt, def[2] * 100.0 / dt, def[3] * 100.0 / dt);
        for (int p = 0; p < RoomObstacles.ALL.length; p++) {
            System.out.println(names[p]);
            boolean[][] m = RoomObstacles.mask(RoomObstacles.ALL[p], 0, false);
            boolean[][] pot = new boolean[16][16];
            boolean[][] before = new boolean[16][];
            for (int i = 0; i < 16; i++) before[i] = m[i].clone();
            for (int[] c2 : RoomObstacles.pots(new net.susu609.the8dungeon.world.WorldRandom(7), m)) pot[c2[0]][c2[1]] = true;
            m = before;
            int c = 0;
            for (int z = 0; z < 16; z++) {
                StringBuilder s = new StringBuilder();
                for (int x = 0; x < 16; x++) {
                    boolean wall = x == 0 || z == 0 || x == 15 || z == 15;
                    boolean door = wall && ((x == 7 || x == 8) || (z == 7 || z == 8)) && !(x == z || x + z == 15);
                    if (m[x][z]) c++;
                    s.append(pot[x][z] ? 'o' : m[x][z] ? '#' : door ? 'D' : wall ? '=' : '.');
                }
                System.out.println(s);
            }
            System.out.printf("coverage %d/196 = %.1f%%%n", c, c * 100.0 / 196);
        }
        System.out.println(fail == 0 ? "ALL OK (3 patterns x 8 orientations)" : fail + " FAILED");
        if (fail > 0) System.exit(1);
    }
}
