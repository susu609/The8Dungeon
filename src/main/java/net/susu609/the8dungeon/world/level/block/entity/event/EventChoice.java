package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attribute;

public record EventChoice(
        String id,
        Attribute attribute,
        double baseChance,
        double statMultiplier
) {
    public double chance(ServerPlayer player) {

        double statValue =
                player.getAttributeValue(
                        attribute);

        double difference = statValue - 5.0;

        double chance =
                baseChance
                        + difference *
                        statMultiplier;

        return Mth.clamp(chance, 0.05, 0.95);
    }
}