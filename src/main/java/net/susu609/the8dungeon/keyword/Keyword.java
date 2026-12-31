package net.susu609.the8dungeon.keyword;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * A word that descriptions color and explain
 * in a small tooltip of its own.
 * <p>
 * Descriptions write it as [id] in the lang
 * files. Numbers of the explanation come
 * from the code (args),
 * never from the lang files.
 */
public enum Keyword {
    BURN(0xFF8A3D,
            ModMobEffectsRegistry.BURN_DAMAGE),
    BLEEDING(0xE8505B,
            ModMobEffectsRegistry.BLEEDING_DAMAGE),
    STUN(0xFFD75E),
    SLOW(0x7CB9E8),
    // When something happens: one color for
    // all of them.
    ON_HIT(Colors.TRIGGER),
    ON_KILL(Colors.TRIGGER),
    ROOM_CLEAR(Colors.TRIGGER),
    COMBAT(Colors.TRIGGER),
    CHARGE(0x7ED67E),
    COOLDOWN(0xD9C7A3),
    STR(Colors.STAT),
    DEX(Colors.STAT),
    CON(Colors.STAT,
            DerivedStatHandler.HEALTH_PER_CON,
            DerivedStatHandler.STAMINA_PER_CON),
    INT(Colors.STAT,
            DerivedStatHandler.MANA_REGEN_PER_INT),
    SPD(Colors.STAT,
            DerivedStatHandler.STAMINA_REGEN_PER_SPD),
    CHA(Colors.STAT,
            DerivedStatHandler.MANA_PER_CHA),
    LCK(Colors.STAT);

    private final int color;
    private final Object[] args;
    Keyword(int color, Object... args) {
        this.color = color;
        this.args = args;
    }

    public static @Nullable Keyword byId(
            String id) {
        for (Keyword keyword : values())
            if (keyword.id().equals(id))
                return keyword;
        return null;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    private boolean isStat() {
        return color == Colors.STAT;
    }

    /**
     * Stats keep the texts of the stat panel.
     */
    public String nameKey() {
        return (isStat() ? "stat." :
                "keyword.") + Susu609Mod.MODID +
                "." + id();
    }

    public String descriptionKey() {
        return nameKey() + ".desc";
    }

    /**
     * The word inside a description. The
     * insertion marks it, see KeywordText
     * .keywordsIn.
     */
    public MutableComponent label() {
        MutableComponent text = isStat() ?
                Component.literal(name()) :
                Component.translatable(
                        nameKey());
        return text.withStyle(style());
    }

    /**
     * First line of its own tooltip.
     */
    public Component title() {
        if (!isStat()) return label();
        return label().append(" (")
                .append(Component.translatable(
                        nameKey())).append(")");
    }

    public Component description() {
        return KeywordText.style(
                Component.translatable(
                        descriptionKey(), args),
                ChatFormatting.GRAY);
    }

    private Style style() {
        return Style.EMPTY.withColor(color)
                .withInsertion(
                        KeywordText.MARK +
                                id());
    }

    private static final class Colors {
        private static final int TRIGGER =
                0xC8A2FF;
        private static final int STAT =
                0x8FD3C4;
    }
}
