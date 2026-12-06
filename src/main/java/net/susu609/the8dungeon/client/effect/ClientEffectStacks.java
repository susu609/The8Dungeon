package net.susu609.the8dungeon.client.effect;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Client copy of StackingMobEffect stacks
 * for every tracked entity.
 * Vanilla only syncs effects of the local
 * player, so mobs need this.
 * Filled by ClientboundEffectStacksPacket;
 * client thread only.
 */
public final class ClientEffectStacks {
    private static final Map<MobEffect,
            Int2IntOpenHashMap>
            STACKS = new HashMap<>();

    private ClientEffectStacks() {
    }

    public static void set(int entityId,
                           MobEffect effect,
                           int stacks) {
        Int2IntOpenHashMap map =
                STACKS.computeIfAbsent(effect,
                        k -> new Int2IntOpenHashMap());
        if (stacks > 0)
            map.put(entityId, stacks);
        else map.remove(entityId);
    }

    public static int get(Entity entity,
                          MobEffect effect) {
        Int2IntOpenHashMap map =
                STACKS.get(effect);
        return map == null ? 0 :
                map.get(entity.getId());
    }

    /**
     * Entity id -> stacks for one effect
     * (live view, may be empty).
     */
    public static Int2IntOpenHashMap all(
            MobEffect effect) {
        return STACKS.computeIfAbsent(effect,
                k -> new Int2IntOpenHashMap());
    }

    public static void clear() {
        STACKS.clear();
    }
}
