package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

import java.util.List;

public class UnknownElixirEntity extends EventPropEntity {

    public UnknownElixirEntity(
            EntityType<? extends EventPropEntity> type,
            Level level) {

        super(type, level);
    }

    @Override
    public List<EventChoice> choices() {

        return List.of(
                new EventChoice(
                        "drink",
                        ModAttributesRegistry.CON.get(),
                        0.55,
                        0.05
                ),
                new EventChoice(
                        "purify",
                        ModAttributesRegistry.INT.get(),
                        0.45,
                        0.05
                )
        );
    }

    @Override
    public String eventTitle() {
        return "Unknown Elixir";
    }

    @Override
    protected void applyResult(
            ServerPlayer player,
            EventChoice choice,
            EventResult result) {

        switch (choice.id()) {

            case "drink" -> {

                if (result == EventResult.SUCCESS) {
                    player.heal(6.0F);
                } else {
                    player.addEffect(
                            new MobEffectInstance(
                                    MobEffects.POISON,
                                    100,
                                    0
                            )
                    );
                }
            }

            case "purify" -> {

                if (result == EventResult.SUCCESS) {
                    player.heal(10.0F);
                }
            }
        }
    }


}