package net.susu609.the8dungeon.dungeon;

import net.minecraft.world.entity.EntityType;
import net.minecraft.server.level.ServerLevel;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.event.EventPropEntity;

import java.util.function.Supplier;

public enum EventType {

    JAMMED_CHEST(
            ModEntitiesRegistry.JAMMED_CHEST,
            40
    ),

    UNKNOWN_ELIXIR(
            ModEntitiesRegistry.UNKNOWN_ELIXIR,
            35
    ),

    ANCIENT_SHRINE(
            ModEntitiesRegistry.ANCIENT_SHRINE,
            25
    );

    private final Supplier<
            ? extends EntityType<
                    ? extends EventPropEntity>> type;

    private final int weight;

    EventType(
            Supplier<? extends EntityType<
                    ? extends EventPropEntity>> type,
            int weight) {

        this.type = type;
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }

    public EventPropEntity create(ServerLevel level) {
        return type.get().create(level);
    }

    public static EventType pick(
            WorldRandom random) {

        int total = 0;

        for (EventType type : values()) {
            total += type.weight();
        }

        int roll = random.nextInt(total);

        for (EventType type : values()) {

            roll -= type.weight();

            if (roll < 0) {
                return type;
            }
        }

        throw new IllegalStateException(
                "Invalid event pool"
        );
    }


}