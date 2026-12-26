package net.susu609.the8dungeon.character;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public enum CharacterClass {

    CLASSLESS("classless", 5),
    ROGUE("rogue", 0);

    public final String id;
    public final int creationBonus;

    CharacterClass(String id, int creationBonus) {
        this.id = id;
        this.creationBonus = creationBonus;
    }

    public static @Nullable CharacterClass byId(String id) {
        for (CharacterClass c : values()) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    public Component displayName() {
        return Component.translatable(
                "class.susu609." + id);
    }

    public Component description() {
        return Component.translatable(
                "class.susu609." + id +
                        ".desc");
    }
}
