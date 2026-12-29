package net.susu609.the8dungeon.client.post;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * Finds the best quality this computer can
 * draw in the allowed time. A level that was
 * too slow is not tried again,
 * so the picture does not change back and
 * forth.
 */
final class AutoQuality {
    /**
     * Frames after a change that say
     * nothing: new shaders, and results of
     * the old level.
     */
    private static final int WARM_UP = 12;
    private static final int WINDOW = 20;
    /**
     * Slow must be fixed soon, but one bad
     * second is not enough.
     */
    private static final int SLOW_WINDOWS = 2;
    private static final int FAST_WINDOWS = 4;
    /**
     * The lowest level may take this many
     * times the allowed time before the
     * effects are given up.
     */
    private static final double GIVE_UP = 2;

    private final double[] window =
            new double[WINDOW];
    private int frames = -WARM_UP;
    private int slow;
    private int fast;
    private VisualQuality level =
            VisualQuality.firstGuess();
    private VisualQuality best =
            VisualQuality.HIGH;

    /**
     * Null = even the lowest level is too
     * slow here, until the player chooses
     * AUTO again.
     */
    @Nullable
    VisualQuality level() {
        return level;
    }

    /**
     * Another window size or a new choice of
     * the player: everything may be
     * different now.
     */
    void restart() {
        if (level == null)
            level = VisualQuality.LOWEST;
        best = VisualQuality.HIGH;
        clear();
    }

    /**
     * @param millis graphics time of one
     *               frame of the effects
     * @param busy   false when there are no
     *               lights to draw: such a
     *               frame is always fast
     */
    void add(double millis, double allowed,
             boolean busy) {
        if (level == null ||
                !busy && millis <= allowed)
            return;
        if (frames >= 0)
            window[frames] = millis;
        if (++frames < WINDOW) return;
        frames = 0;
        Arrays.sort(window);
        judge(window[WINDOW / 2], allowed);
    }

    private void judge(double millis,
                       double allowed) {
        VisualQuality higher = level.higher();
        boolean canRise = higher != null &&
                level != best &&
                millis * higher.cost /
                        level.cost < allowed;
        slow = millis > allowed ? slow + 1 : 0;
        fast = canRise ? fast + 1 : 0;
        if (slow >= SLOW_WINDOWS && (level !=
                VisualQuality.LOWEST ||
                millis > allowed * GIVE_UP)) {
            level = level.lower();
            best = level;
            clear();
        } else if (fast >= FAST_WINDOWS) {
            level = higher;
            clear();
        }
    }

    private void clear() {
        frames = -WARM_UP;
        slow = 0;
        fast = 0;
    }
}
