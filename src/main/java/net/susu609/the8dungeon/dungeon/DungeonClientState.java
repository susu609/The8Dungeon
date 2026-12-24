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
    private static volatile DungeonLayout layout;

    private DungeonClientState() {
    }

    public static void apply(boolean present, long seed) {
        visited = Set.of();
        ready = false;
        layout = present ? DungeonLayout.generate(new WorldRandom(seed), DungeonParams.current()) : null;
    }

    // null nếu chưa có dungeon.
    public static DungeonLayout layout() {
        return layout;
    }

    public static void setVisited(int[] ids) {
        if (layout == null) return;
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
