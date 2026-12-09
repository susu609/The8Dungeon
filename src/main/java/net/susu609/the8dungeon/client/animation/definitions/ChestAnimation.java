package net.susu609.the8dungeon.client.animation.definitions;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

public class ChestAnimation {
    public static final AnimationDefinition
            CHEST_OPEN =
            AnimationDefinition.Builder.withLength(
                            0.5F)
                    .addAnimation("lid",
                            new AnimationChannel(
                                    AnimationChannel.Targets.ROTATION,
                                    new Keyframe(
                                            0.0F,
                                            KeyframeAnimations.degreeVec(
                                                    0.0F,
                                                    0.0F,
                                                    0.0F),
                                            AnimationChannel.Interpolations.LINEAR),
                                    new Keyframe(
                                            0.25F,
                                            KeyframeAnimations.degreeVec(
                                                    -105.0F,
                                                    0.0F,
                                                    0.0F),
                                            AnimationChannel.Interpolations.LINEAR),
                                    new Keyframe(
                                            0.35F,
                                            KeyframeAnimations.degreeVec(
                                                    -85.0F,
                                                    0.0F,
                                                    0.0F),
                                            AnimationChannel.Interpolations.LINEAR),
                                    new Keyframe(
                                            0.45F,
                                            KeyframeAnimations.degreeVec(
                                                    -90.0F,
                                                    0.0F,
                                                    0.0F),
                                            AnimationChannel.Interpolations.LINEAR)
                            ))
                    .build();
}