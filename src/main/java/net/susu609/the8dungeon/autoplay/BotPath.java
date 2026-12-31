package net.susu609.the8dungeon.autoplay;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import net.susu609.the8dungeon.world.level.block.entity.PropEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Breadth-first search over the floor cells of the given rooms. Dungeon floors are flat, so
 * one layer of cells is enough. Gates count as open: BotBrain opens them on the way.
 */
final class BotPath {
    private static final int[][] STEPS =
            {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private final ServerLevel level;
    private final List<AABB> rooms;
    private final List<AABB> props;
    private final Map<BlockPos, Boolean> freeCells = new HashMap<>();

    BotPath(ServerLevel level, List<AABB> rooms) {
        this.level = level;
        this.rooms = rooms;
        this.props = rooms.stream()
                .flatMap(room -> level.getEntitiesOfClass(PropEntity.class, room,
                        p -> !(p instanceof GateEntity) && p.canBeCollidedWith()).stream())
                .map(p -> p.getBoundingBox().deflate(0.01)).toList();
    }

    /**
     * Center of the first cell on the way to the nearest cell that {@code arrived} accepts, else to
     * the cell closest to the goal. Null when already there.
     */
    @Nullable Vec3 nextStep(BlockPos from, BlockPos goal, Predicate<BlockPos> arrived) {
        Map<BlockPos, BlockPos> cameFrom = new HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(from));
        cameFrom.put(from, from);
        BlockPos closest = from;
        while (!open.isEmpty()) {
            BlockPos cell = open.poll();
            if (arrived.test(cell)) {
                closest = cell;
                break;
            }
            if (cell.distSqr(goal) < closest.distSqr(goal)) closest = cell;
            for (int[] step : STEPS) {
                BlockPos next = cell.offset(step[0], 0, step[1]);
                if (cameFrom.containsKey(next) || !canStep(cell, step)) continue;
                cameFrom.put(next, cell);
                open.add(next);
            }
        }
        if (closest.equals(from)) return null;
        while (!cameFrom.get(closest).equals(from)) closest = cameFrom.get(closest);
        return Vec3.atBottomCenterOf(closest);
    }

    /** A diagonal step needs both side cells too, or the body would catch on the corner. */
    boolean canStep(BlockPos from, int[] step) {
        return isFree(from.offset(step[0], 0, step[1]))
                && (step[0] == 0 || step[1] == 0
                || isFree(from.offset(step[0], 0, 0)) && isFree(from.offset(0, 0, step[1])));
    }

    /** Free neighbour cell farthest from the threats; null when no neighbour is better than staying. */
    @Nullable Vec3 stepAway(BlockPos from, List<Vec3> threats) {
        Vec3 best = null;
        double bestDistance = nearest(Vec3.atBottomCenterOf(from), threats);
        for (int[] step : STEPS) {
            if (!canStep(from, step)) continue;
            Vec3 cell = Vec3.atBottomCenterOf(from.offset(step[0], 0, step[1]));
            double distance = nearest(cell, threats);
            if (distance <= bestDistance) continue;
            best = cell;
            bestDistance = distance;
        }
        return best;
    }

    private static double nearest(Vec3 cell, List<Vec3> threats) {
        return threats.stream().mapToDouble(cell::distanceToSqr).min().orElse(0);
    }

    private boolean isFree(BlockPos cell) {
        return freeCells.computeIfAbsent(cell.immutable(), this::computeFree);
    }

    private boolean computeFree(BlockPos cell) {
        Vec3 center = Vec3.atBottomCenterOf(cell);
        if (rooms.stream().noneMatch(room -> room.contains(center))) return false;
        AABB body = new AABB(cell).expandTowards(0, 1, 0);
        return level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()
                && level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty()
                && props.stream().noneMatch(body::intersects);
    }
}
