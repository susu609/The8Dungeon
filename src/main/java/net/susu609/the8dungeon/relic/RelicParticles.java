package net.susu609.the8dungeon.relic;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Particle shapes shared by Relics. */
final class RelicParticles {
    private static final double STEP = 0.4;
    /** First point of a line, away from the player's own eyes. */
    private static final double START = 1;

    private RelicParticles() {
    }

    /** From the hand height of the player to end. */
    static void line(ServerPlayer player, Vec3 end, ParticleOptions particle) {
        ServerLevel level = player.serverLevel();
        Vec3 from = player.getEyePosition().subtract(0, 0.3, 0);
        Vec3 way = end.subtract(from);
        for (double at = START; at < way.length(); at += STEP) {
            Vec3 point = from.add(way.normalize().scale(at));
            level.sendParticles(particle, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }
}
