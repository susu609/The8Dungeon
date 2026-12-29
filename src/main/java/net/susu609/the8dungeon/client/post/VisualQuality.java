package net.susu609.the8dungeon.client.post;

import com.sun.management.OperatingSystemMXBean;

import javax.annotation.Nullable;
import java.lang.management.ManagementFactory;

/**
 * How much work VisualEffects may do, from
 * weak to strong computers. The size of the
 * light pixels is always the same.
 */
enum VisualQuality {
    /**
     * Light and shadows only.
     */
    LOWEST(1, 4, 2, 2, false, 2, 10),
    LOW(1.6, 4, 4, 4, true, 4, 8),
    MEDIUM(2.6, 3, 6, 6, true, 5, 6),
    HIGH(5.2, 2, 8, 8, true, 5, 4);

    /**
     * Size of the first bloom image: 2 = a
     * quarter of the screen.
     */
    static final int BLOOM_START = 2;
    private static final long SMALL_MEMORY =
            6L << 30;

    /**
     * Graphics time in a room full of
     * lights, compared to LOWEST. Measured,
     * only used to guess the next level.
     */
    final double cost;
    /**
     * One light ray start per this many
     * screen pixels in each direction.
     */
    final int lightScale;
    /**
     * Lights that cast shadows. The others
     * only shine, or their surroundings
     * would look like a shadow.
     */
    final int shadowLights;
    /**
     * Mobs and solid entities that cast a
     * shadow.
     */
    final int bodies;
    /**
     * Bloom and color grading.
     */
    final boolean glow;
    /**
     * Size of the last and widest bloom
     * image, each step halves it.
     */
    final int bloomEnd;
    /**
     * Client ticks for one look at all
     * blocks near the camera, at least 2.
     * The work is spread over them.
     */
    final int scanInterval;

    VisualQuality(double cost, int lightScale,
                  int shadowLights, int bodies,
                  boolean glow, int bloomEnd,
                  int scanInterval) {
        this.cost = cost;
        this.lightScale = lightScale;
        this.shadowLights = shadowLights;
        this.bodies = bodies;
        this.glow = glow;
        this.bloomEnd = bloomEnd;
        this.scanInterval = scanInterval;
    }

    /**
     * Where AutoQuality starts, before it
     * has measured anything.
     */
    static VisualQuality firstGuess() {
        return ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean system
                &&
                system.getTotalMemorySize() <=
                        SMALL_MEMORY ? LOWEST :
                LOW;
    }

    @Nullable
    VisualQuality lower() {
        return this == LOWEST ? null :
                values()[ordinal() - 1];
    }

    @Nullable
    VisualQuality higher() {
        return this == HIGH ? null :
                values()[ordinal() + 1];
    }
}
