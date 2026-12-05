package net.susu609.the8dungeon.rune;

/**
 * Cơ chế hoạt động của Rune. Bảng chép từ
 * MODES của rune-forge-v0.7.3.html:
 * archetype, layout, rồi 4 dấu (trigger,
 * condition, target, behavior; "none" =
 * không có).
 * Mỗi mode ứng với đúng một dòng của HTML;
 * tổ hợp ngoài bảng này CHƯA có quy tắc.
 */
public enum RuneMode {
    BOOST("crest", "vertical", "none", "none",
            "none", "none"),
    PASSIVE("spine", "vertical", "none", "none",
            "none", "none"),
    HIT("cross", "horizontal", "hit", "none",
            "none", "none"),
    KILL("cross", "horizontal", "kill", "none",
            "none", "none"),
    CRITICAL("cross", "horizontal", "critical",
            "none", "none", "none"),
    STACKING("totem", "vertical", "hit", "none",
            "none", "stacking"),
    LOW_SELF("seal", "stack", "none", "low",
            "self", "none"),
    LOW_ENEMY("seal", "stack", "none", "low",
            "enemy", "none"),
    FULL_CHARGE("seal", "stack", "full_charge",
            "none", "enemy", "none"),
    ROOM_CLEAR("cross", "horizontal",
            "room_clear", "none", "none",
            "none"),
    PERIODIC("spine", "vertical", "periodic",
            "none", "none", "none"),
    AREA("branch", "diagonal", "none", "none",
            "area", "none"),
    CHANCE("seal", "stack", "none", "chance",
            "none", "none"),
    DURATION("spine", "vertical", "none",
            "none", "none", "duration"),
    COOLDOWN("seal", "stack", "none", "none",
            "none", "cooldown");

    public final String archetype, layout,
            trigger, condition, target,
            behavior;

    RuneMode(String archetype, String layout,
             String trigger, String condition,
             String target, String behavior) {
        this.archetype = archetype;
        this.layout = layout;
        this.trigger = trigger;
        this.condition = condition;
        this.target = target;
        this.behavior = behavior;
    }
}
