package net.susu609.the8dungeon.rune;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Nguồn dữ liệu DUY NHẤT của một Rune.
 * Gameplay đọc effect/mode/params; DataGen
 * suy ra hình ảnh từ
 * effect (glyph + Halo) và mode (archetype +
 * dấu). Không có danh sách texture thứ hai.
 *
 * @param glyphs override glyph đã duyệt (như
 *              STARTERS trong HTML: VT, WI,
 *               HT...), null = dùng glyph
 *               mặc định của effect
 * @param params giá trị số cho
 *               gameplay/tooltip (flat,
 *               percent, amount, threshold,
 *               chance, ticks, radius, max).
 *               KHÔNG ảnh hưởng hình ảnh:
 *               HTML không đọc giá trị số.
 */
public record RuneDefinition(String id,
                             String name,
                             RuneEffectType effect,
                             RuneMode mode,
                             Map<String,
                                     Double> params,
                             String glyphs,
                             boolean roundDown) {

    private static final Pattern ID =
            Pattern.compile("[a-z0-9_]+");

    public RuneDefinition {
        if (!ID.matcher(id).matches())
            throw new IllegalArgumentException(
                    "ID Rune chỉ gồm a-z 0-9 " +
                            "_: " +
                            id);
        params = Map.copyOf(params);
    }

    /**
     * Numeric parameter, 0 when the rune
     * does not set it.
     */
    public double param(String key) {
        return params.getOrDefault(key, 0.0);
    }

    public static Builder builder(String id) {
        return new Builder(id);
    }

    public static final class Builder {
        private final String id;
        private String name;
        private RuneEffectType effect;
        private RuneMode mode;
        private String glyphs;
        private boolean roundDown;
        private final Map<String, Double>
                params = new LinkedHashMap<>();

        private Builder(String id) {
            this.id = id;
            this.name = id;
        }

        public Builder name(String n) {
            name = n;
            return this;
        }

        // ----- hiệu ứng -----
        public Builder increaseStat(
                RuneEffectType stat,
                double flat) {
            if (!stat.isStat())
                throw new IllegalArgumentException(
                        stat +
                                " không phải " +
                                "chỉ số");
            return effect(stat).param("flat",
                    flat);
        }

        public Builder increaseStatPercent(
                RuneEffectType stat, double p) {
            return effect(stat).param("percent",
                    p);
        }

        public Builder increaseDamage(
                double p) {
            return effect(
                    RuneEffectType.DAMAGE).param(
                    "percent", p);
        }

        public Builder reduceDamage(double p) {
            return effect(
                    RuneEffectType.REDUCTION).param(
                    "percent", p);
        }

        public Builder heal(double hp) {
            return effect(
                    RuneEffectType.HEAL).param(
                    "amount", hp);
        }

        public Builder healPercent(double p) {
            return effect(RuneEffectType.HEAL)
                    .param("percent", p);
        }

        public Builder increaseStaminaRegen(double p) {
            return effect(RuneEffectType.STAMINA_REGEN)
                    .param("percent", p);
        }

        public Builder reduceStaminaCost(double p) {
            return effect(RuneEffectType.STAMINA_COST)
                    .param("percent", p);
        }

        public Builder increaseManaRegen(double p) {
            return effect(RuneEffectType.MANA_REGEN)
                    .param("percent", p);
        }

        public Builder effect(
                RuneEffectType e) {
            if (effect != null && effect != e)
                throw new IllegalStateException(
                        "Rune '" + id +
                                "': nhiều " +
                                "hiệu ứng " +
                                "chính (" +
                                effect + ", " +
                                e
                                +
                                ") chưa có " +
                                "quy tắc hình" +
                                " ảnh; hãy " +
                                "tách thành " +
                                "Rune riêng " +
                                "hoặc đề xuất" +
                                " quy tắc");
            effect = e;
            return this;
        }

        // ----- cơ chế (mỗi Rune đúng một
        // mode, như MODES của HTML) -----
        public Builder whenHealthBelow(
                double r) {
            return mode(
                    RuneMode.LOW_SELF).param(
                    "threshold", r);
        }

        public Builder whenEnemyHealthBelow(
                double r) {
            return mode(
                    RuneMode.LOW_ENEMY).param(
                    "threshold", r);
        }

        public Builder onHit() {
            return mode(RuneMode.HIT);
        }

        public Builder onKill() {
            return mode(RuneMode.KILL);
        }

        public Builder onCrit() {
            return mode(RuneMode.CRITICAL);
        }

        public Builder onRoomClear() {
            return mode(RuneMode.ROOM_CLEAR);
        }

        public Builder periodic(int ticks) {
            return mode(
                    RuneMode.PERIODIC).param(
                    "ticks", ticks);
        }

        public Builder onFullCharge() {
            return mode(RuneMode.FULL_CHARGE);
        }

        public Builder stacksOnHit(int max) {
            return mode(
                    RuneMode.STACKING).param(
                    "max", max);
        }

        public Builder perCombat() {
            return param("per_combat", 1.0);
        }

        public Builder withChance(double p) {
            return mode(RuneMode.CHANCE).param(
                    "chance", p);
        }

        public Builder cooldown(int ticks) {
            return mode(
                    RuneMode.COOLDOWN).param(
                    "ticks", ticks);
        }

        public Builder duration(int ticks) {
            return mode(
                    RuneMode.DURATION).param(
                    "ticks", ticks);
        }

        public Builder area(double radius) {
            return mode(RuneMode.AREA).param(
                    "radius", radius);
        }

        public Builder passive() {
            return mode(RuneMode.PASSIVE);
        }
        public Builder mode(RuneMode m) {
            if (mode != null && mode != m)
                throw new IllegalStateException(
                        "Rune '" + id +
                                "': tổ hợp cơ" +
                                " chế " +
                                mode + " + " + m
                                +
                                " chưa có " +
                                "mapping " +
                                "trong MODES;" +
                                " không tự " +
                                "bịa quy tắc");
            mode = m;
            return this;
        }

        /**
         * Chọn glyph riêng đã duyệt (ví dụ
         * "VT" thay "CO").
         */
        public Builder glyphs(String g) {
            glyphs = g;
            return this;
        }

        public Builder roundDown() {
            roundDown = true;
            return this;
        }

        private Builder param(String k,
                              double v) {
            params.put(k, v);
            return this;
        }

        public RuneDefinition build() {
            if (effect == null)
                throw new IllegalStateException(
                        "Rune '" + id +
                                "' chưa có " +
                                "hiệu ứng");
            // ĐOÁN: không nêu cơ chế thì chỉ
            // số = boost (tăng trực tiếp),
            // hiệu ứng khác = passive.
            RuneMode m = mode != null ? mode :
                    effect.isStat() ?
                            RuneMode.BOOST :
                            RuneMode.PASSIVE;
            return new RuneDefinition(id, name,
                    effect, m, params, glyphs
                    , roundDown);
        }
    }
}
