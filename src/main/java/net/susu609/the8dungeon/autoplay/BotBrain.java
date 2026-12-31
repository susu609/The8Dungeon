package net.susu609.the8dungeon.autoplay;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.DungeonBuilder;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Door;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.world.combat.MeleeCover;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Fixed rules, checked every tick: fight while the room is in COMBAT, else walk to the nearest
 * unexplored room, boss last. It ignores chests, Runes, events and the shop.
 */
final class BotBrain {
    /** Backs off after a swing until this much of the attack cooldown is back. */
    private static final float RETREAT_BELOW = 0.5F;
    private static final double RETREAT_RANGE = 3;
    private static final double COMFORT_RANGE = 2;
    private static final double CREEPER_RANGE = 5;
    /** Same height as MeleeCover: above a pot, below the room obstacles. */
    private static final double WALL_LINE = 1.25;
    private static final int TIRED_TICKS = 20;
    private static final double GATE_RANGE = 3;

    private final BotPlayer bot;
    private final BotProfile profile;
    private int ticksInReach;
    private int tiredTicks;
    private String action = "";

    BotBrain(BotPlayer bot, BotProfile profile) {
        this.bot = bot;
        this.profile = profile;
    }

    void tick() {
        DungeonView view = DungeonView.of(bot.serverLevel());
        if (view == null) return;
        Room room = view.roomAtChunk(bot.getBlockX() >> 4, bot.getBlockZ() >> 4);
        if (room == null) return;
        if (tiredTicks > 0) tiredTicks--;
        switch (view.data().state(room.id())) {
            case COMBAT -> fight(view, room);
            case CLEARED -> explore(view, room);
            default -> walkTo(view, List.of(room), DungeonBuilder.roomCenter(view.origin(), room), cell -> false);
        }
    }

    /** The history gets a line only when the bot changes its mind. */
    private void setAction(String next) {
        if (action.equals(next)) return;
        action = next;
        AutoPlay.note("ACTION", next);
    }

    // ---------- Fight ----------

    private void fight(DungeonView view, Room room) {
        List<Mob> mobs = mobsOf(view, room);
        Mob target = mobs.stream().min(Comparator.comparingDouble(bot::distanceToSqr)).orElse(null);
        if (target == null) return;
        bot.lookAt(target.getBoundingBox().getCenter());
        if (shouldRetreat(target)) {
            ticksInReach = 0;
            setAction("back off from " + AutoPlay.nameOf(target));
            retreat(view, room, mobs);
        } else if (canHit(target)) {
            ticksInReach++;
            setAction("face " + AutoPlay.nameOf(target));
            // Closes in, so the target does not slip out of reach during the reaction time.
            if (bot.distanceTo(target) > COMFORT_RANGE) bot.walkTowards(target.position());
            tryStrike(target);
        } else {
            ticksInReach = 0;
            setAction("approach " + AutoPlay.nameOf(target));
            walkTo(view, List.of(room), target.position(), cell -> canHitFrom(cell, target));
        }
    }

    private List<Mob> mobsOf(DungeonView view, Room room) {
        String tag = RoomTag.of(room);
        return bot.level().getEntitiesOfClass(Mob.class, DungeonBuilder.roomBox(view.origin(), room),
                m -> m.isAlive() && m.getTags().contains(tag));
    }

    private boolean shouldRetreat(Mob target) {
        double distance = bot.distanceTo(target);
        if (target instanceof Creeper creeper && creeper.getSwellDir() > 0) return distance < CREEPER_RANGE;
        return distance < RETREAT_RANGE
                && (tiredTicks > 0 || bot.getAttackStrengthScale(0.5F) < RETREAT_BELOW);
    }

    private void retreat(DungeonView view, Room room, List<Mob> mobs) {
        BotPath path = pathIn(view, List.of(room));
        Vec3 step = path.stepAway(bot.blockPosition(), mobs.stream().map(Mob::position).toList());
        if (step != null) bot.walkTowards(step);
    }

    private boolean canHit(Mob target) {
        AABB box = target.getBoundingBox();
        double reach = bot.getEntityReach();
        return box.distanceToSqr(bot.getEyePosition()) <= reach * reach
                && bot.hasLineOfSight(target) && !MeleeCover.blocks(bot, target);
    }

    /** A mob behind a low wall may be close and still out of reach, so the path leads around the wall. */
    private boolean canHitFrom(BlockPos cell, Mob target) {
        Vec3 feet = Vec3.atBottomCenterOf(cell);
        // Height is left out: a hopping slime would change the plan with every hop.
        double height = target.getBoundingBox().minY;
        if (target.getBoundingBox().distanceToSqr(new Vec3(feet.x, height, feet.z))
                > COMFORT_RANGE * COMFORT_RANGE) return false;
        Vec3 from = feet.add(0, WALL_LINE, 0);
        Vec3 to = new Vec3(target.getX(), from.y, target.getZ());
        return bot.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, bot)).getType() == HitResult.Type.MISS;
    }

    private void tryStrike(Mob target) {
        if (ticksInReach < profile.reactionTicks() || bot.getAttackStrengthScale(0.5F) < 1F) return;
        if (bot.strike(target)) return;
        AutoPlay.note("TIRED", "swing refused, stamina too low");
        tiredTicks = TIRED_TICKS;
    }

    // ---------- Explore ----------

    private void explore(DungeonView view, Room room) {
        Room next = nextRoom(view, room);
        if (next == null) return;
        Door door = doorBetween(view, room, next);
        Vec3 center = DungeonBuilder.doorCenter(door, view.origin());
        setAction("go to room " + next.id() + " " + view.layout().roleOf(next));
        openGate(center);
        Vec3 inside = insideDoor(view, center, next);
        walkTo(view, List.of(room, next), inside, floorCell(view, inside)::equals);
    }

    /** First room on the way to the nearest unexplored one; the boss only when nothing else is left. */
    private static @Nullable Room nextRoom(DungeonView view, Room from) {
        Map<Integer, Integer> cameFrom = new HashMap<>(Map.of(from.id(), from.id()));
        ArrayDeque<Integer> open = new ArrayDeque<>(List.of(from.id()));
        Integer goal = null;
        while (!open.isEmpty()) {
            int id = open.poll();
            if (view.data().state(id) != RoomState.CLEARED) {
                goal = id;
                if (view.layout().roleOf(view.room(id)) != Role.BOSS) break;
                continue;
            }
            for (Door door : view.layout().doors()) {
                int next = door.oppositeRoom(id);
                if (next >= 0 && cameFrom.putIfAbsent(next, id) == null) open.add(next);
            }
        }
        if (goal == null) return null;
        while (cameFrom.get(goal) != from.id()) goal = cameFrom.get(goal);
        return view.room(goal);
    }

    private static Door doorBetween(DungeonView view, Room a, Room b) {
        return view.layout().doors().stream()
                .filter(d -> d.oppositeRoom(a.id()) == b.id()).findFirst().orElseThrow();
    }

    /** Deep enough past the door for RoomEntry to start the room. */
    private static Vec3 insideDoor(DungeonView view, Vec3 door, Room next) {
        AABB core = DungeonBuilder.roomBox(view.origin(), next).deflate(3.5, 0, 3.5);
        return new Vec3(Math.min(core.maxX, Math.max(core.minX, door.x)), door.y,
                Math.min(core.maxZ, Math.max(core.minZ, door.z)));
    }

    private void openGate(Vec3 door) {
        if (bot.position().distanceToSqr(door) > GATE_RANGE * GATE_RANGE) return;
        for (GateEntity gate : bot.level().getEntitiesOfClass(GateEntity.class,
                AABB.ofSize(door, 1, 1, 1), g -> !g.isOpen() && !g.isLocked())) {
            bot.use(gate);
        }
    }

    // ---------- Walk ----------

    private void walkTo(DungeonView view, List<Room> rooms, Vec3 goal, Predicate<BlockPos> arrived) {
        Vec3 step = pathIn(view, rooms).nextStep(floorCell(view, bot.position()), floorCell(view, goal), arrived);
        if (step == null) return;
        bot.lookAt(step.add(0, bot.getEyeHeight(), 0));
        bot.walkTowards(step);
    }

    private static BlockPos floorCell(DungeonView view, Vec3 pos) {
        return BlockPos.containing(pos.x, view.origin().getY() + 1, pos.z);
    }

    private BotPath pathIn(DungeonView view, List<Room> rooms) {
        return new BotPath(bot.serverLevel(),
                rooms.stream().map(r -> DungeonBuilder.roomBox(view.origin(), r)).toList());
    }
}
