package net.susu609.the8dungeon.character;

import net.minecraft.network.chat.Component;

public enum CharacterTrait {

    // Positive
    STRONG("strong", 3, "strength"),
    HEALTHY("healthy", 3, "constitution"),
    LUCKY("lucky", 3, "luck"),
    QUICK("quick", 3, "speed"),

    // Negative
    WEAK("weak", -3, "strength"),
    FRAIL("frail", -3, "constitution"),
    UNLUCKY("unlucky", -3, "luck"),
    SLOW("slow", -3, "speed");

    public final String id;
    public final int cost;
    public final String group;

    CharacterTrait(String id, int cost, String group) {
        this.id = id;
        this.cost = cost;
        this.group = group;
    }

    public static CharacterTrait byId(String id) {
        for (CharacterTrait trait : values()) {
            if (trait.id.equals(id)) return trait;
        }
        return null;
    }

    public boolean isPositive() {
        return cost > 0;
    }

    public boolean isNegative() {
        return cost < 0;
    }

    public boolean conflictsWith(CharacterTrait other) {
        return this != other && group.equals(other.group);
    }

    public Component displayName() {
        return Component.translatable(
                "trait.susu609." + id);
    }

    public Component description() {
        return Component.translatable(
                "trait.susu609." + id +
                        ".desc");
    }
}
