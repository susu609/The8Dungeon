package net.susu609.the8dungeon.client.post;

import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * What the player chose. The key goes
 * through them in this order.
 */
public enum VisualMode {
    OFF(null),
    /**
     * AutoQuality chooses.
     */
    AUTO(null),
    LOWEST(VisualQuality.LOWEST),
    LOW(VisualQuality.LOW),
    MEDIUM(VisualQuality.MEDIUM),
    HIGH(VisualQuality.HIGH);

    @Nullable
    final VisualQuality quality;

    VisualMode(
            @Nullable VisualQuality quality) {
        this.quality = quality;
    }

    VisualMode next() {
        return values()[(ordinal() + 1) %
                values().length];
    }

    Component message() {
        return Component.translatable(
                "message.susu609" +
                        ".visual_effects." +
                        name().toLowerCase(
                                Locale.ROOT));
    }
}
