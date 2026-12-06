package net.susu609.the8dungeon.mixin;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Sets Mob.lootTable, the per-entity death
 * loot table vanilla saves as
 * "DeathLootTable". Vanilla has no setter.
 */
@Mixin(Mob.class)
public interface MobAccessor {
    @Accessor("lootTable")
    void susu609$setLootTable(
            ResourceLocation table);
}
