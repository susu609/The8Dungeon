package net.susu609.the8dungeon.dungeon;

import net.susu609.the8dungeon.world.WorldRandom;

import java.util.HashSet;
import java.util.Set;

/**
 * Layout dungeon phía client, dựng lại từ seed server gửi xuống.
 * Không import gì của client nên an toàn khi server dedicated nạp lớp này.
 */
public final class DungeonClientState {

    private static Set<Integer> visited = Set.of();
    private static boolean ready;
    private static long seed;
    private static int floor;
    private static volatile DungeonLayout layout;

    private DungeonClientState() {
    }

    public static void apply(boolean present, long seed) {
        apply(present, seed, present ? 1 : 0);
    }

    public static void apply(boolean present, long seed, int floor) {
        visited = Set.of();
        ready = false;
        boolean active = present && floor > 0;
        DungeonClientState.seed = active ? seed : 0L;
        DungeonClientState.floor = active ? floor : 0;
        // Phase 3.1 transports floor identity; per-floor generation follows separately.
        layout = active ? DungeonLayout.generate(new WorldRandom(seed), DungeonParams.current()) : null;
    }

    // null nếu chưa có dungeon.
    public static DungeonLayout layout() {
        return layout;
    }

    public static int floor() {
        return floor;
    }

    public static void setVisited(long seed, int floor, int[] ids) {
        if (layout == null || DungeonClientState.seed != seed || DungeonClientState.floor != floor) return;
        Set<Integer> next = new HashSet<>();
        for (int id : ids) next.add(id);
        visited = Set.copyOf(next);
        ready = true;
    }

    public static boolean ready() {
        return ready;
    }

    public static Set<Integer> visited() {
        return visited;
    }
}
