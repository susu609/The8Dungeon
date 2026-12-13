package net.susu609.the8dungeon.rune;

import java.util.*;
import java.util.function.Consumer;

import static net.susu609.the8dungeon.rune.RuneEffectType.*;

/**
 * Nơi khai báo Rune. Thêm Rune mới = thêm
 * một lệnh register(...); texture tự sinh
 * khi runData.
 */
public final class RuneRegistry {
    private static final Map<String,
            RuneDefinition>
            RUNES = new LinkedHashMap<>();

    static {
        // 7 Rune stat đã duyệt. Glyph
        // override khớp STARTERS của HTML
        // (VT, WI, SL, FN).
        register("might", r -> r.name("Might")
                .increaseStat(STR, 1)
                .increaseStatPercent(STR, 0.20)
                .roundDown());
        register("finesse",
                r -> r.name("Finesse")
                        .increaseStat(DEX, 1)
                        .increaseStatPercent(
                                DEX, 0.20)
                        .roundDown());
        register("vitality",
                r -> r.name("Vitality")
                        .increaseStat(CON, 1)
                        .increaseStatPercent(
                                CON, 0.20)
                        .roundDown()
                        .glyphs("VT"));
        register("wisdom", r -> r.name("Wisdom")
                .increaseStat(INT, 1)
                .increaseStatPercent(INT, 0.20)
                .roundDown().glyphs("WI"));
        register("celerity",
                r -> r.name("Celerity")
                        .increaseStat(SPD, 1)
                        .increaseStatPercent(
                                SPD, 0.20)
                        .roundDown());
        register("soul", r -> r.name("Soul")
                .increaseStat(CHA, 1)
                .increaseStatPercent(CHA, 0.20)
                .roundDown().glyphs("SL"));
        register("fortune",
                r -> r.name("Fortune")
                        .increaseStat(LCK, 1)
                        .increaseStatPercent(
                                LCK, 0.20)
                        .roundDown()
                        .glyphs("FN"));
        // 3 Rune có dấu (bảng nghiệm thu mục
        // 10).
        register("last_stand",
                r -> r.name("Last Stand")
                        .reduceDamage(0.15)
                        .whenHealthBelow(0.25)
                        .glyphs("LS"));
        register("harvest",
                r -> r.name("Harvest").heal(2)
                        .onKill().glyphs("HT"));
        register("momentum",
                r -> r.name("Momentum")
                        .increaseDamage(0.05)
                        .stacksOnHit(5)
                        .glyphs("MR"));
        register("last_stand", r -> r.name("Last Stand")
                .reduceDamage(0.40)
                .whenHealthBelow(0.30)
                .glyphs("LS"));

        register("harvest", r -> r.name("Harvest")
                .heal(2)
                .onKill()
                .glyphs("HT"));

        register("momentum", r -> r.name("Momentum")
                .increaseDamage(0.05)
                .stacksOnHit(5)
                .perCombat()
                .glyphs("MR"));

        register("execution", r -> r.name("Execution")
                .increaseDamage(0.20)
                .whenEnemyHealthBelow(0.25));

        register("guard", r -> r.name("Guard")
                .reduceDamage(0.08)
                .passive());

        register("renewal", r -> r.name("Renewal")
                .healPercent(0.10)
                .onRoomClear());

        register("breath", r -> r.name("Breath")
                .increaseStaminaRegen(0.20)
                .passive());

        register("efficiency", r -> r.name("Efficiency")
                .reduceStaminaCost(0.15)
                .passive());

        register("flow", r -> r.name("Flow")
                .increaseManaRegen(0.20)
                .passive());
    }

    private RuneRegistry() {
    }

    public static RuneDefinition register(
            String id,
            Consumer<RuneDefinition.Builder> setup) {
        RuneDefinition.Builder b =
                RuneDefinition.builder(id);
        setup.accept(b);
        RuneDefinition def = b.build();
        if (RUNES.putIfAbsent(id, def) != null)
            throw new IllegalStateException(
                    "Trùng id Rune: " + id);
        return def;
    }

    /**
     * null nếu id không tồn tại.
     */
    public static RuneDefinition get(
            String id) {
        return RUNES.get(id);
    }

    /**
     * Vị trí 0.. theo thứ tự đăng ký (dùng
     * cho predicate model). Thêm Rune mới
     * nên thêm ở cuối.
     */
    public static int index(String id) {
        return List.copyOf(RUNES.keySet())
                .indexOf(id);
    }

    public static Collection<RuneDefinition> all() {
        return Collections.unmodifiableCollection(RUNES.values()); }
}
