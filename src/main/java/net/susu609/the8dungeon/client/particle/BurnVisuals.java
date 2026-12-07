package net.susu609.the8dungeon.client.particle;

/**
 * Pure math for Burn visuals (no Minecraft
 * classes, checked with plain
 * javac: tools/burn-visuals). Only the
 * visual intensity is capped here;
 * gameplay stacks and damage are not touched.
 */
public final class BurnVisuals {
    /**
     * Visual cap: from this stack count on,
     * visuals stop growing.
     */
    public static final int VISUAL_CAP_STACKS =
            20;
    public static final double
            MAX_EMBERS_PER_SECOND = 16.0;
    public static final double
            MAX_ASH_PER_SECOND = 8.0;
    /**
     * Ash starts above this stack count.
     */
    public static final int ASH_FROM_STACKS =
            10;

    /**
     * Absorbs float rounding so e.g. 20 x 0
     * .3 counts as 6.
     */
    private static final double EPS = 1e-9;

    private BurnVisuals() {
    }

    private static int visualStacks(
            int stacks) {
        return Math.max(0,
                Math.min(VISUAL_CAP_STACKS,
                        stacks));
    }

    /**
     * Dynamic light level 0..15: 1 stack ->
     * 6, 20+ stacks -> 15.
     */
    public static int lightLevel(int stacks) {
        int s = visualStacks(stacks);
        if (s == 0) return 0;
        return Math.min(15, 5 + (s + 1) / 2);
    }

    /**
     * Embers per second: 1 per stack, max 16
     * (the body flame is the main effect now,
     * embers are only detail).
     */
    public static double embersPerSecond(
            int stacks) {
        return Math.min(MAX_EMBERS_PER_SECOND,
                1.0 * visualStacks(stacks));
    }

    /**
     * Burn V3: height of the body flame as a
     * share of the vanilla entity-fire height
     * (which reaches above the head), 0..1.
     * 1-2 feet, 3-5 legs, 6-10 torso,
     * 11-19 almost all, 20+ whole body.
     */
    public static float flameCoverage(
            int stacks) {
        if (stacks <= 0) return 0f;
        if (stacks <= 2) return 0.2f;
        if (stacks <= 5) return 0.35f;
        if (stacks <= 10) return 0.55f;
        if (stacks < VISUAL_CAP_STACKS)
            return 0.75f;
        return 1f;
    }

    /**
     * Ash per second: 0 up to 10 stacks,
     * then 0.8 per stack, max 8.
     */
    public static double ashPerSecond(
            int stacks) {
        int s = visualStacks(stacks);
        return Math.max(0.0,
                Math.min(MAX_ASH_PER_SECOND,
                        (s - ASH_FROM_STACKS) *
                                0.8));
    }

    /**
     * Sparks sent once per damage tick: 3..10.
     */
    public static int sparksPerHit(int stacks) {
        int s = visualStacks(stacks);
        if (s == 0) return 0;
        return Math.min(10, 3 + s / 3);
    }

    /**
     * Fractional spawn accumulator: adds
     * perSecond/20 to carry and
     * returns how many particles to spawn
     * this tick in the integer
     * part; the caller keeps
     * {@link #carryAfter} for the next tick.
     */
    public static int spawnCount(double carry,
                                 double perSecond) {
        return (int) Math.floor(
                carry + perSecond / 20.0 + EPS);
    }

    public static double carryAfter(
            double carry, double perSecond) {
        double total = carry + perSecond / 20.0;
        return Math.max(0.0, total -
                Math.floor(total + EPS));
    }
}
