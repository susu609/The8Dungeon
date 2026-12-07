package net.susu609.the8dungeon.client.light;

/**
 * Implemented on LevelRenderer by the
 * ModLevelRenderer mixin.
 */
public interface DynamicLightRenderer {
    /**
     * True when the ViewArea exists, i.e.
     * setSectionDirty is safe to call.
     */
    boolean susu609$sectionsReady();
}
