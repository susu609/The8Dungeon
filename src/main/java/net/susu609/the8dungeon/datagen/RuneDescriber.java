package net.susu609.the8dungeon.datagen;

import net.minecraft.network.chat.Component;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.rune.RuneDefinition;

import java.util.Locale;
import java.util.Map;

public final class RuneDescriber {

    private static final String PREFIX =
            "rune.susu609.description.";

    private RuneDescriber() {
    }

    public static Component describe(
            RuneDefinition d) {
        Map<String, Double> p = d.params();

        String percent = pct(
                p.getOrDefault("percent", 0.0));

        String threshold = pct(
                p.getOrDefault("threshold", 0.0));

        return switch (d.effect()) {

            case STR, DEX, CON, INT, CHA, LCK, SPD ->
                    describeStat(d);

            case DAMAGE -> switch (d.mode()) {
                case STACKING -> tr(
                        p.getOrDefault("per_combat", 0.0) == 1.0
                                ? "damage_stacking_combat"
                                : "damage_stacking",
                        percent,
                        n(p.getOrDefault("max", 1.0)));

                case LOW_ENEMY -> tr(
                        "damage_low_enemy",
                        percent, threshold);

                case PASSIVE -> tr(
                        "damage", percent);

                default -> unsupported(d);
            };

            case REDUCTION -> switch (d.mode()) {
                case LOW_SELF -> tr(
                        "reduction_low_self",
                        percent, threshold);

                case PASSIVE -> tr(
                        "reduction", percent);

                default -> unsupported(d);
            };

            case HEAL -> switch (d.mode()) {
                case KILL -> tr(
                        "heal_on_kill",
                        n(p.getOrDefault("amount", 0.0)));

                case ROOM_CLEAR -> tr(
                        "heal_percent_room_clear",
                        percent);

                default -> unsupported(d);
            };

            case STAMINA_REGEN ->
                    tr("stamina_regen", percent);

            case STAMINA_COST ->
                    tr("stamina_cost", percent);

            case MANA_REGEN ->
                    tr("mana_regen", percent);

            default -> unsupported(d);
        };
    }

    private static Component describeStat(RuneDefinition d) {
        Map<String, Double> p = d.params();

        Component stat = Keyword.valueOf(
                d.effect().name()).label();

        if (p.containsKey("flat")
                && p.containsKey("percent")) {
            return tr(
                    "stat_combined",
                    n(p.get("flat")),
                    pct(p.get("percent")),
                    stat);
        }

        if (p.containsKey("flat")) {
            return tr("stat_flat",
                    n(p.get("flat")), stat);
        }

        return tr("stat_percent",
                pct(p.getOrDefault("percent", 0.0)),
                stat);
    }

    private static Component tr(
            String key, Object... args) {
        return Component.translatable(
                PREFIX + key, args);
    }

    private static Component unsupported(
            RuneDefinition d) {
        return tr("unsupported",
                d.effect().name(),
                d.mode().name());
    }

    private static String pct(double value) {
        return n(value * 100) + "%";
    }

    private static String n(double value) {
        return value == Math.rint(value)
                ? String.valueOf((long) value)
                : String.format(Locale.ROOT, "%.1f", value);
    }
}