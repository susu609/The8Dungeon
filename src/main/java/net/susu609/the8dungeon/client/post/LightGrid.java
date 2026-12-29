package net.susu609.the8dungeon.client.post;

import net.minecraft.core.BlockPos;

/**
 * Which blocks near the camera let light
 * through, and how far light walks between
 * them.
 */
final class LightGrid {
    /**
     * pixel_light.fsh has the same sizes.
     */
    static final int SIZE = 32;
    static final int HEIGHT = 16;
    /**
     * Walks longer than this do not matter:
     * the brightest light ends after 15 blocks.
     */
    private static final int MAX_PATH = 48;

    private final boolean[] open =
            new boolean[SIZE * SIZE * HEIGHT];
    private final int[] queue =
            new int[open.length];
    private BlockPos origin = BlockPos.ZERO;

    static int index(int x, int y, int z) {
        return x + SIZE * (z + SIZE * y);
    }

    BlockPos origin() {
        return origin;
    }

    void moveTo(BlockPos center) {
        origin = center.offset(-SIZE / 2,
                -HEIGHT / 2, -SIZE / 2);
    }

    /**
     * -1 outside the grid.
     */
    int index(BlockPos pos) {
        int x = pos.getX() - origin.getX();
        int y = pos.getY() - origin.getY();
        int z = pos.getZ() - origin.getZ();
        return x < 0 || y < 0 || z < 0 ||
                x >= SIZE || y >= HEIGHT ||
                z >= SIZE ? -1 : index(x, y, z);
    }

    void setOpen(int index, boolean value) {
        open[index] = value;
    }

    /**
     * Steps from start to every block, plus
     * 1; 0 = cannot be reached. Light walks
     * the same way in vanilla.
     */
    byte[] pathsFrom(int start) {
        byte[] paths = new byte[open.length];
        if (start < 0) return paths;
        paths[start] =
                1; // the start itself may be
        // solid, like glowstone
        queue[0] = start;
        int end = 1;
        for (int head = 0; head < end; head++) {
            int cell = queue[head];
            if (paths[cell] > MAX_PATH)
                continue;
            int x = cell % SIZE;
            int z = cell / SIZE % SIZE;
            int y = cell / (SIZE * SIZE);
            byte next =
                    (byte) (paths[cell] + 1);
            if (x > 0) end =
                    visit(paths, cell - 1, next,
                            end);
            if (x < SIZE - 1) end =
                    visit(paths, cell + 1, next,
                            end);
            if (z > 0) end =
                    visit(paths, cell - SIZE,
                            next, end);
            if (z < SIZE - 1) end =
                    visit(paths, cell + SIZE,
                            next, end);
            if (y > 0) end = visit(paths,
                    cell - SIZE * SIZE, next,
                    end);
            if (y < HEIGHT - 1) end =
                    visit(paths,
                            cell + SIZE * SIZE,
                            next, end);
        }
        return paths;
    }

    private int visit(byte[] paths, int cell,
                      byte value, int end) {
        if (!open[cell] || paths[cell] != 0)
            return end;
        paths[cell] = value;
        queue[end] = cell;
        return end + 1;
    }
}
