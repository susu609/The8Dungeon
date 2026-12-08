package net.susu609.the8dungeon.world.entity.ai;

/**
 * Read-only view of a paced MeleeAttackGoal
 * (see ModMeleeAttackGoal). Used by tests.
 */
public interface PacedMelee {
    /**
     * Ticks left in windup, 0 if none.
     */
    int susu609$windupTicks();

    /**
     * Ticks left in recovery, 0 if none.
     */
    int susu609$recoveryTicks();
}
