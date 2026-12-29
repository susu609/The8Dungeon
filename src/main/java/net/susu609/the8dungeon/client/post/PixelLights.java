package net.susu609.the8dungeon.client.post;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Picks the lights the shader works with. A
 * light keeps its slot while it is needed
 * and fades in and out,
 * so shadows do not jump when the player
 * walks from one light to the next.
 */
final class PixelLights {
    static final int COUNT = 8;
    /**
     * Per client tick: a full change takes 6
     * ticks.
     */
    private static final float FADE_STEP =
            1F / 6F;
    /**
     * A light in use counts as this many
     * blocks closer, so two equal lights do
     * not swap all the time.
     */
    private static final int KEEP_BONUS = 3;

    private final Slot[] slots =
            new Slot[COUNT];

    static Vec3 heldLight(Entity entity,
                          float partialTick) {
        return entity.getPosition(partialTick)
                .add(0, entity.getEyeHeight() *
                        0.5, 0);
    }

    /**
     * Null = free.
     */
    @Nullable
    Slot slot(int index) {
        return slots[index];
    }

    boolean isEmpty() {
        return Arrays.stream(slots)
                .allMatch(Objects::isNull);
    }

    void clear() {
        for (int i = 0; i < COUNT; i++)
            slots[i] = null;
    }

    void tick() {
        for (int i = 0; i < COUNT; i++) {
            Slot slot = slots[i];
            if (slot == null) continue;
            slot.fade = Math.min(1F, slot.fade +
                    (slot.wanted ? FADE_STEP :
                            -FADE_STEP));
            slot.shadow = Mth.clamp(
                    slot.shadow +
                            (slot.casting ?
                                    FADE_STEP :
                                    -FADE_STEP),
                    0F, 1F);
            if (slot.fade <= 0F)
                slots[i] = null;
        }
    }

    /**
     * @param shadowLights how many of them
     *                     cast shadows, the
     *                     nearest first
     */
    void choose(LightGrid grid,
                List<Source> sources,
                BlockPos camera,
                int shadowLights) {
        Map<Object, Source> wanted =
                nearest(grid, sources, camera);
        Set<Object> casting =
                wanted.keySet().stream()
                        .limit(shadowLights)
                        .collect(
                                Collectors.toSet());
        for (Slot slot : slots) {
            if (slot == null) continue;
            Source source = wanted.remove(
                    slot.source.key);
            slot.wanted = source != null;
            if (source != null)
                slot.source = source;
        }
        // Without a free slot a new light
        // waits for the next scan, an old
        // one is fading out by then.
        for (Source source : wanted.values())
            addToFreeSlot(source);
        for (Slot slot : slots) {
            if (slot == null) continue;
            slot.casting = casting.contains(
                    slot.source.key);
            slot.paths = grid.pathsFrom(
                    grid.index(
                            slot.source.block));
        }
    }

    /**
     * Distance is the way light has to walk,
     * so a light behind a wall is far away
     * or not there at all.
     */
    private Map<Object, Source> nearest(
            LightGrid grid,
            List<Source> sources,
            BlockPos camera) {
        byte[] fromCamera = grid.pathsFrom(
                grid.index(camera));
        Map<Source, Integer> costs =
                new HashMap<>();
        for (Source source : sources) {
            int index =
                    grid.index(source.block);
            if (index < 0 ||
                    fromCamera[index] == 0)
                continue;
            costs.put(source,
                    fromCamera[index] -
                            source.level -
                            keepBonus(
                                    source.key));
        }
        List<Source> sorted =
                new ArrayList<>(costs.keySet());
        sorted.sort(Comparator.comparingInt(
                costs::get));
        Map<Object, Source> nearest =
                new LinkedHashMap<>();
        for (Source source : sorted.subList(0,
                Math.min(COUNT, sorted.size())))
            nearest.put(source.key, source);
        return nearest;
    }

    private int keepBonus(Object key) {
        for (Slot slot : slots) {
            if (slot != null && slot.wanted &&
                    slot.source.key.equals(key))
                return slot.casting ?
                        2 * KEEP_BONUS :
                        KEEP_BONUS;
        }
        return 0;
    }

    private void addToFreeSlot(Source source) {
        for (int i = 0; i < COUNT; i++) {
            if (slots[i] == null) {
                slots[i] = new Slot(source);
                return;
            }
        }
    }

    /**
     * @param key what stays the same between
     *           two scans: the block
     *            position or the entity
     */
    record Source(Object key, Vec3 pos,
                  BlockPos block, int level,
                  Vec3 color,
                  @Nullable Entity entity) {
    }

    static final class Slot {
        private Source source;
        private byte[] paths;
        private boolean wanted = true;
        private float fade;
        private boolean casting;
        private float shadow;

        private Slot(Source source) {
            this.source = source;
        }

        Vec3 position(float partialTick) {
            Entity entity = source.entity;
            return entity == null ? source.pos :
                    heldLight(entity,
                            partialTick);
        }

        int level() {
            return source.level;
        }

        Vec3 color() {
            return source.color;
        }

        float fade() {
            return fade;
        }

        /**
         * 0 = shines through everything, 1 =
         * full shadows.
         */
        float shadow() {
            return shadow;
        }

        /**
         * See LightGrid.pathsFrom.
         */
        byte[] paths() {
            return paths;
        }
    }
}
