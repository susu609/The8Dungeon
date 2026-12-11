package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.world.entity.AnimationState;

public interface ChestVisual {

    boolean isOpen();

    AnimationState getOpenAnimationState();
}