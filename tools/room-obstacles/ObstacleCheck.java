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
        for (int p = 0; p < RoomObstacles.ALL.length; p++) {
            System.out.println(names[p]);
            boolean[][] m = RoomObstacles.mask(RoomObstacles.ALL[p], 0, false);
            int c = 0;
            for (int z = 0; z < 16; z++) {
                StringBuilder s = new StringBuilder();
                for (int x = 0; x < 16; x++) {
                    boolean wall = x == 0 || z == 0 || x == 15 || z == 15;
                    boolean door = wall && ((x == 7 || x == 8) || (z == 7 || z == 8)) && !(x == z || x + z == 15);
                    if (m[x][z]) c++;
                    s.append(m[x][z] ? '#' : door ? 'D' : wall ? '=' : '.');
                }
                System.out.println(s);
            }
            System.out.printf("coverage %d/196 = %.1f%%%n", c, c * 100.0 / 196);
        }
        System.out.println(fail == 0 ? "ALL OK (3 patterns x 8 orientations)" : fail + " FAILED");
        if (fail > 0) System.exit(1);
    }
}
