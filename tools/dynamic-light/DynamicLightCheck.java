package net.susu609.the8dungeon.client.light;

/** Plain checks for DynamicLightMath (run via check.sh). */
public final class DynamicLightCheck {
    private static int fails;

    private static void eq(String name, long want, long got) {
        if (want != got) {
            fails++;
            System.out.println("FAIL " + name + ": want " + want + " got " + got);
        }
    }

    public static void main(String[] a) {
        eq("lerp mid", 15, Math.round(DynamicLightMath.lerp(0.5, 10, 20)));
        eq("lerp 0", 10, Math.round(DynamicLightMath.lerp(0, 10, 20)));
        // Source exactly at a block center: full luminance.
        eq("center", 14, DynamicLightMath.lightAt(0.5, 0.5, 0.5, 14, 0, 0, 0));
        // Sub-block move changes the result (no BlockPos rounding).
        eq("near", 13, DynamicLightMath.lightAt(0.5, 0.5, 0.5, 14, 1, 0, 0));
        eq("shifted", 14, DynamicLightMath.lightAt(1.4, 0.5, 0.5, 14, 1, 0, 0));
        eq("far", 0, DynamicLightMath.lightAt(0.5, 0.5, 0.5, 14, 20, 0, 0));
        eq("clamp", 15, DynamicLightMath.lightAt(0.5, 0.5, 0.5, 20, 0, 0, 0));
        eq("minSec", -1, DynamicLightMath.minSection(5, 14));
        eq("maxSec", 1, DynamicLightMath.maxSection(5, 14));
        eq("jitter", 0, DynamicLightMath.changed(0, 0, 0, 14, 0.01, 0, 0, 14, 0.05) ? 1 : 0);
        eq("moved", 1, DynamicLightMath.changed(0, 0, 0, 14, 0.2, 0, 0, 14, 0.05) ? 1 : 0);
        System.out.println(fails == 0 ? "OK" : fails + " failed");
        System.exit(fails == 0 ? 0 : 1);
    }
}
