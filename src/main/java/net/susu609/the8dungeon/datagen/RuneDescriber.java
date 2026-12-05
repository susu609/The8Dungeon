package net.susu609.the8dungeon.datagen;

import net.susu609.the8dungeon.rune.RuneDefinition;

import java.util.Locale;
import java.util.Map;

/**
 * Sinh tooltip (en/vi) từ cùng
 * RuneDefinition: hiệu ứng + giá trị, rồi cơ
 * chế.
 */
public final class RuneDescriber {
    private RuneDescriber() {
    }

    public static String describe(
            RuneDefinition d, boolean vi) {
        Map<String, Double> p = d.params();
        String e = switch (d.effect()) {
            case STR, DEX, CON, INT, CHA, LCK,
                 SPD -> {
                String s = d.effect().name();
                String flat =
                        p.containsKey("flat") ?
                                "+" +
                                        n(p.get("flat")) +
                                        " " +
                                        s : "";
                String pct = p.containsKey(
                        "percent") ? "+" +
                        pct(p.get("percent")) +
                        " " + s : "";
                yield flat.isEmpty() ? pct :
                        pct.isEmpty() ? flat :
                                flat + ", " +
                                        pct;
            }
            case DAMAGE -> "+" +
                    pct(p.getOrDefault(
                            "percent", 0.0)) +
                    (vi ? " sát thương" :
                            " damage");
            case REDUCTION -> "-" +
                    pct(p.getOrDefault(
                            "percent", 0.0)) +
                    (vi ?
                            " sát thương nhận" +
                                    " vào" :
                            " damage taken");
            case HEAL ->
                    (vi ? "hồi " : "heal ") +
                            n(p.getOrDefault(
                                    "amount",
                                    0.0)) +
                            (vi ? " máu" :
                                    " HP");
            default -> d.effect().name()
                    .toLowerCase(
                            Locale.ROOT); //
            // ĐOÁN: chưa có mẫu câu cho các
            // effect còn lại
        };
        String m = switch (d.mode()) {
            case BOOST, PASSIVE -> "";
            case HIT -> vi ? "khi đánh trúng" :
                    "on hit";
            case KILL -> vi ? "khi hạ quái" :
                    "on kill";
            case CRITICAL ->
                    vi ? "khi chí mạng" :
                            "on critical hit";
            case STACKING -> (vi ?
                    "khi đánh trúng, cộng dồn" +
                            " tối đa " :
                    "on hit, stacks up to ") +
                    n(p.getOrDefault("max",
                            1.0));
            case LOW_SELF ->
                    (vi ? "khi máu dưới " :
                            "below ") +
                            pct(p.getOrDefault(
                                    "threshold",
                                    0.0)) +
                            (vi ? "" :
                                    " health");
            case LOW_ENEMY ->
                    (vi ? "khi kẻ địch dưới " :
                            "vs enemies below" +
                                    " ") +
                            pct(p.getOrDefault(
                                    "threshold",
                                    0.0)) +
                            (vi ? " máu" :
                                    " health");
            case FULL_CHARGE -> vi ?
                    "với đòn đánh hồi chiêu " +
                            "đầy" :
                    "on fully charged attacks";
            case ROOM_CLEAR ->
                    vi ? "khi dọn phòng" :
                            "on room clear";
            case PERIODIC ->
                    (vi ? "mỗi " : "every ") +
                            n(p.getOrDefault(
                                    "ticks",
                                    20.0) /
                                    20) + "s";
            case AREA -> (vi ? "bán kính " :
                    "radius ") +
                    n(p.getOrDefault("radius",
                            0.0));
            case CHANCE ->
                    pct(p.getOrDefault("chance",
                            0.0)) +
                            (vi ? " xác suất" :
                                    " chance");
            case DURATION ->
                    (vi ? "trong " : "for ") +
                            n(p.getOrDefault(
                                    "ticks",
                                    0.0) / 20) +
                            "s";
            case COOLDOWN ->
                    (vi ? "hồi chiêu " :
                            "cooldown ") +
                            n(p.getOrDefault(
                                    "ticks",
                                    0.0) / 20) +
                            "s";
        };
        return m.isEmpty() ? e : e + " " + m;
    }

    private static String pct(double r) {
        return n(r * 100) + "%";
    }

    private static String n(double v) {
        return v == Math.rint(v) ?
                String.valueOf((long) v) :
                String.format(Locale.ROOT,
                        "%.1f", v);
    }
}
