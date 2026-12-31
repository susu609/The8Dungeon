package net.susu609.the8dungeon.relic;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiPredicate;

/**
 * What an aimed Relic would reach, shown to
 * its user before it runs (client
 * RelicAiming and AimZoneRenderer).
 * The hit rules stay in RelicTargets, so the
 * zone and the effect cannot disagree.
 *
 * @param range     length of the line or
 *                  radius of the circle, in
 *                  blocks
 * @param canAffect false marks the aimed
 *                  enemy as one the Relic
 *                  would not work on
 */
public record AimZone(Shape shape, double range,
                      BiPredicate<Player,
                              Mob> canAffect) {

    /**
     * LINE: along the crosshair to the first
     * enemy or block. CIRCLE: around the
     * player.
     */
    public enum Shape {LINE, CIRCLE}

    public static AimZone line(double range) {
        return new AimZone(Shape.LINE, range,
                (player, enemy) -> true);
    }

    public static AimZone circle(
            double radius) {
        return new AimZone(Shape.CIRCLE, radius,
                (player, enemy) -> true);
    }

    public AimZone onlyFor(
            BiPredicate<Player, Mob> canAffect) {
        return new AimZone(shape, range,
                canAffect);
    }
}
