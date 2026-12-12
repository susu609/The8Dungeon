package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

import java.util.List;

public class AncientShrineEntity extends EventPropEntity {

    public AncientShrineEntity(
            EntityType<? extends EventPropEntity> type,
            net.minecraft.world.level.Level level) {

        super(type, level);
    }

    @Override
    public List<EventChoice> choices() {

        return List.of(
                new EventChoice(
                        "pray",
                        ModAttributesRegistry.CHA.get(),
                        0.60,
                        0.05
                ),
                new EventChoice(
                        "invoke",
                        ModAttributesRegistry.LCK.get(),
                        0.35,
                        0.05
                )
        );
    }

    @Override
    public String eventTitle() {
        return "Ancient Shrine";
    }

    @Override
    protected void applyResult(
            ServerPlayer player,
            EventChoice choice,
            EventResult result) {

        boolean success =
                result == EventResult.SUCCESS;

        MobEffectInstance effect = switch (choice.id()) {

            case "pray" -> success
                    ? new MobEffectInstance(
                    MobEffects.DAMAGE_RESISTANCE,
                    1200, 0)
                    : new MobEffectInstance(
                    MobEffects.WEAKNESS,
                    400, 0);

            case "invoke" -> success
                    ? new MobEffectInstance(
                    MobEffects.DAMAGE_BOOST,
                    1800, 0)
                    : new MobEffectInstance(
                    MobEffects.WEAKNESS,
                    800, 0);

            default -> throw new IllegalArgumentException(
                    "Unknown choice: " + choice.id());
        };

        player.addEffect(effect);
    }
}