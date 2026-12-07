package net.susu609.the8dungeon.client.particle;

/** Plain-Java checks for BurnVisuals (run tools/burn-visuals/check.sh). */
public final class BurnVisualsCheck {
    private static int failed;

    private static void eq(String name, double want, double got) {
        if (Math.abs(want - got) > 1e-9) {
            failed++;
            System.out.println("FAIL " + name + ": want " + want + " got " + got);
        }
    }

    public static void main(String[] args) {
        eq("light 0", 0, BurnVisuals.lightLevel(0));
        eq("light 1", 6, BurnVisuals.lightLevel(1));
        eq("light 20", 15, BurnVisuals.lightLevel(20));
        eq("light 256", 15, BurnVisuals.lightLevel(256));
        eq("ash 10", 0, BurnVisuals.ashPerSecond(10));
        eq("ash 5", 0, BurnVisuals.ashPerSecond(5));
        eq("total 20", 24, BurnVisuals.embersPerSecond(20)
                + BurnVisuals.ashPerSecond(20));
        eq("total 200 capped", 24, BurnVisuals.embersPerSecond(200)
                + BurnVisuals.ashPerSecond(200));
        eq("embers 3", 3, BurnVisuals.embersPerSecond(3));
        eq("cover 0", 0, BurnVisuals.flameCoverage(0));
        eq("cover 20", 1, BurnVisuals.flameCoverage(20));
        for (int s = 0; s < 300; s++) {
            if (BurnVisuals.flameCoverage(s + 1) < BurnVisuals.flameCoverage(s))
                eq("cover monotonic " + s, 0, 1);
        }
        eq("sparks 0", 0, BurnVisuals.sparksPerHit(0));
        eq("sparks 1", 3, BurnVisuals.sparksPerHit(1));
        eq("sparks 99", 9, BurnVisuals.sparksPerHit(99));
        for (int s = 0; s < 300; s++) {
            if (BurnVisuals.lightLevel(s + 1) < BurnVisuals.lightLevel(s))
                eq("light monotonic " + s, 0, 1);
        }
        // accumulator: 6/s over 20 ticks spawns exactly 6
        double carry = 0;
        int n = 0;
        for (int t = 0; t < 20; t++) {
            n += BurnVisuals.spawnCount(carry, 6);
            carry = BurnVisuals.carryAfter(carry, 6);
        }
        eq("accumulator 6/s", 6, n);
        System.out.println(failed == 0 ? "OK" : failed + " failed");
        if (failed != 0) System.exit(1);
    }
}
