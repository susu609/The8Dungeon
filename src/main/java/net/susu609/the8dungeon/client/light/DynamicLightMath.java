package net.susu609.the8dungeon.client.light;

/**
 * Pure math for entity dynamic lights (no
 * Minecraft classes,
 * so it can be checked with plain javac:
 * tools/dynamic-light).
 */
public final class DynamicLightMath {
    private DynamicLightMath() {
    }

    /**
     * Linear interpolation between the
     * previous and current tick.
     */
    public static double lerp(
            double partialTick, double prev,
            double cur) {
        return prev +
                (cur - prev) * partialTick;
    }

    /**
     * Light level (0..15) that a source of
     * the given luminance at the
     * exact (non-rounded) position adds to
     * the block whose minimum
     * corner is (bx, by, bz). Distance is
     * measured to the block center.
     */
    public static int lightAt(double sx,
                              double sy,
                              double sz,
                              int luminance,
                              int bx, int by,
                              int bz) {
        if (luminance <= 0) {
            return 0;
        }
        double dx = bx + 0.5 - sx;
        double dy = by + 0.5 - sy;
        double dz = bz + 0.5 - sz;
        double dist = Math.sqrt(
                dx * dx + dy * dy + dz * dz);
        double level = luminance - dist;
        if (level <= 0) {
            return 0;
        }
        return Math.min(15,
                (int) Math.ceil(level));
    }

    /**
     * Section coordinate (16 blocks) of the
     * lowest block a source can reach.
     */
    public static int minSection(double coord,
                                 int luminance) {
        return Math.floorDiv((int) Math.floor(
                coord - luminance), 16);
    }

    /**
     * Section coordinate of the highest
     * block a source can reach.
     */
    public static int maxSection(double coord,
                                 int luminance) {
        return Math.floorDiv((int) Math.floor(
                coord + luminance), 16);
    }

    /**
     * True when a source moved or changed
     * enough to need a relight.
     * Tiny jitters below the epsilon are
     * ignored.
     */
    public static boolean changed(double ax,
                                  double ay,
                                  double az,
                                  int aLum,
                                  double bx,
                                  double by,
                                  double bz,
                                  int bLum,
                                  double epsilon) {
        return aLum != bLum ||
                Math.abs(ax - bx) > epsilon
                || Math.abs(ay - by) > epsilon
                || Math.abs(az - bz) > epsilon;
    }
}
