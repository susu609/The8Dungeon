package net.susu609.the8dungeon.world.combat;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.effect.StackingMobEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Areas where mobs and their projectiles skip one tick out of five, so all they do runs at 80% speed.
 * Players and their projectiles are never slowed; Burn and Bleeding keep their pace.
 */
@EventBusSubscriber(modid = Susu609Mod.MODID)
public final class SlowedTime {
    private static final int SKIP_EVERY = 5;
    public static final int SLOW_PERCENT =
            100 / SKIP_EVERY;
    private static final int PARTICLE_PERIOD = 10;

    private record Area(AABB box, long until) {
    }

    private static final Map<ServerLevel, List<Area>> AREAS = new WeakHashMap<>();
    /** Paused for the running level tick only, so the pause never reaches a save. */
    private static final List<Entity> PAUSED = new ArrayList<>();

    private SlowedTime() {
    }

    public static void start(ServerLevel level, AABB box, int ticks) {
        AREAS.computeIfAbsent(level, key -> new ArrayList<>()).add(new Area(box, level.getGameTime() + ticks));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (!(event.level instanceof ServerLevel level) || !AREAS.containsKey(level)) return;
        if (event.phase == TickEvent.Phase.END) {
            resume();
            return;
        }
        List<Area> areas = AREAS.get(level);
        areas.removeIf(area -> area.until() <= level.getGameTime());
        if (areas.isEmpty()) AREAS.remove(level);
        if (level.getGameTime() % PARTICLE_PERIOD == 0) areas.forEach(area -> showSand(level, area));
        if (level.getGameTime() % SKIP_EVERY == 0) areas.forEach(area -> pause(level, area));
    }

    private static void pause(ServerLevel level, Area area) {
        for (Entity entity : level.getEntities((Entity) null, area.box(), SlowedTime::isSlowed)) {
            // Already paused by an overlapping area, or not ticking anyway.
            if (!entity.canUpdate()) continue;
            entity.canUpdate(false);
            // The level still counts this tick; take it back, so timers on tickCount slow down too.
            entity.tickCount--;
            // Clients move projectiles on their own: send the real position.
            if (entity instanceof Projectile) entity.hasImpulse = true;
            if (entity instanceof LivingEntity living) StackingMobEffect.tickPaused(living);
            PAUSED.add(entity);
        }
    }

    private static boolean isSlowed(Entity entity) {
        if (entity instanceof Projectile projectile) return !(projectile.getOwner() instanceof Player);
        return entity instanceof Mob mob && mob.isAlive() && !mob.isInvulnerable();
    }

    private static void resume() {
        PAUSED.forEach(entity -> entity.canUpdate(true));
        PAUSED.clear();
    }

    /** Sand trickles from everything that is slowed. */
    private static void showSand(ServerLevel level, Area area) {
        BlockParticleOption sand = new BlockParticleOption(ParticleTypes.FALLING_DUST,
                Blocks.SAND.defaultBlockState());
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area.box(), SlowedTime::isSlowed))
            level.sendParticles(sand, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 2, 0.25, 0.1, 0.25,
                    0);
    }
}
