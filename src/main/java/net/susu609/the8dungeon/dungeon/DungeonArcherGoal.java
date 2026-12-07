package net.susu609.the8dungeon.dungeon;

import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;

/**
 * Bow combat of a dungeon Skeleton Archer.
 * Replaces vanilla RangedBowAttackGoal only
 * for archers marked by RoomMob.equip (see
 * mixin ModAbstractSkeleton); every other
 * skeleton keeps vanilla AI.
 * <p>
 * Ammo is the real arrow stack in the off
 * hand: saved with the entity (HandItems),
 * dropped on death by ownership loot, and
 * shrunk by one only when an arrow is
 * actually fired. With no arrows left the
 * mixin swaps this goal for a melee goal.
 * Server side only (goals never run on the
 * client).
 */
public class DungeonArcherGoal extends Goal {

    /**
     * persistentData flag set by RoomMob.equip.
     */
    public static final String KEY =
            "susu609:dungeon_archer";
    public static final int MIN_ARROWS = 8;
    public static final int MAX_ARROWS = 12;

    /**
     * Fires from up to this distance; farther
     * away (or without line of sight) it walks
     * closer. Room floor is 14x14.
     */
    static final double SHOOT_RANGE = 10.0D;
    /**
     * Steps back when the target is closer.
     */
    static final double KEEP_AWAY = 4.0D;
    /**
     * Bow draw time before a shot, ticks.
     */
    static final int DRAW_TICKS = 25;
    /**
     * Pause after a shot, ticks.
     */
    static final int RECOVER_TICKS = 35;
    /**
     * Longest single back-off, ticks.
     */
    static final int RETREAT_TICKS = 30;
    /**
     * No back-off for this long after one.
     */
    static final int RETREAT_COOLDOWN = 80;

    private final AbstractSkeleton mob;
    private int recover;
    private int retreatTicks;
    private int retreatCooldown;

    public DungeonArcherGoal(
            AbstractSkeleton mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE,
                Flag.LOOK));
    }

    public static boolean isArcher(Mob mob) {
        return mob.getPersistentData()
                .getBoolean(KEY);
    }

    /**
     * Marks mob as a dungeon archer and gives
     * it MIN..MAX_ARROWS arrows in the off
     * hand. Called by RoomMob.equip.
     */
    public static void arm(Mob mob) {
        mob.getPersistentData()
                .putBoolean(KEY, true);
        RandomSource r = mob.getRandom();
        int n = MIN_ARROWS + r.nextInt(
                MAX_ARROWS - MIN_ARROWS + 1);
        mob.setItemSlot(EquipmentSlot.OFFHAND,
                new ItemStack(Items.ARROW, n));
    }

    public static int arrows(Mob mob) {
        ItemStack s = mob.getOffhandItem();
        return s.getItem() instanceof ArrowItem
                ? s.getCount() : 0;
    }

    /**
     * Bow in main hand and arrows left.
     */
    public static boolean canShoot(Mob mob) {
        return mob.getMainHandItem().getItem()
                instanceof BowItem
                && arrows(mob) > 0;
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive()
                && canShoot(mob);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mob.setAggressive(true);
    }

    @Override
    public void stop() {
        mob.setAggressive(false);
        mob.stopUsingItem();
        mob.getNavigation().stop();
        retreatTicks = 0;
    }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) return;
        double d2 = mob.distanceToSqr(t);
        boolean sees = mob.getSensing()
                .hasLineOfSight(t);
        mob.getLookControl()
                .setLookAt(t, 30F, 30F);
        if (recover > 0) recover--;
        if (retreatCooldown > 0)
            retreatCooldown--;

        // 1. Out of range or blocked: walk
        // closer, cancel any draw (no arrow
        // is spent on a cancelled draw).
        if (!sees || d2 > SHOOT_RANGE
                * SHOOT_RANGE) {
            mob.stopUsingItem();
            mob.getNavigation().moveTo(t, 1.0D);
            retreatTicks = 0;
            return;
        }
        mob.getNavigation().stop();

        // 2. Too close: back off for a short
        // while, then hold ground for a
        // cooldown instead of fleeing forever.
        if (d2 < KEEP_AWAY * KEEP_AWAY
                && retreatCooldown == 0) {
            mob.getMoveControl()
                    .strafe(-0.6F, 0F);
            mob.lookAt(t, 30F, 30F);
            if (++retreatTicks >=
                    RETREAT_TICKS) {
                retreatTicks = 0;
                retreatCooldown =
                        RETREAT_COOLDOWN;
            }
        } else {
            retreatTicks = 0;
        }

        // 3. Draw, release, recover.
        if (!mob.isUsingItem()) {
            if (recover == 0)
                mob.startUsingItem(
                        InteractionHand.MAIN_HAND);
            return;
        }
        if (mob.getTicksUsingItem()
                < DRAW_TICKS) return;
        mob.stopUsingItem();
        mob.performRangedAttack(t,
                BowItem.getPowerForTime(
                        DRAW_TICKS));
        spendArrow();
        recover = RECOVER_TICKS;
    }

    /**
     * One arrow per real shot. Emptying the
     * slot goes through setItemSlot, which
     * re-runs reassessWeaponGoal -> melee.
     */
    private void spendArrow() {
        ItemStack s = mob.getOffhandItem();
        s.shrink(1);
        if (s.isEmpty())
            mob.setItemSlot(
                    EquipmentSlot.OFFHAND,
                    ItemStack.EMPTY);
    }
}
