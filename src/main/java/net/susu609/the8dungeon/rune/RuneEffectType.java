package net.susu609.the8dungeon.rune;

/**
 * Hiệu ứng chính của Rune. Bảng này chép từ
 * EFFECTS của rune-forge-v0.7.3.html
 * (key, glyph mặc định, halo). DEX là BỔ
 * SUNG so với HTML gốc (theo bộ ảnh 7 stat
 * đã duyệt).
 * Cố tình không tham chiếu
 * ModAttributesRegistry: runData chạy sớm,
 * RegistryObject chưa bind.
 */
public enum RuneEffectType {
    STR("ST", Halo.OFFENSE),
    DEX("DX", Halo.UTILITY),
    CON("CO", Halo.DEFENSE),
    INT("IN", Halo.UTILITY),
    CHA("CH", Halo.RESOURCE),
    LCK("LK", Halo.UTILITY),
    SPD("SP", Halo.UTILITY),
    DAMAGE("DM", Halo.OFFENSE),
    REDUCTION("GD", Halo.DEFENSE),
    KNOCKBACK("RL", Halo.DEFENSE),
    HEAL("HP", Halo.RECOVERY),
    STAMINA_REGEN("BR", Halo.RESOURCE),
    STAMINA_COST("EF", Halo.RESOURCE),
    MANA_REGEN("MR", Halo.RESOURCE),
    MANA_COST("FW", Halo.RESOURCE),
    MANA_MAX("SL", Halo.RESOURCE),
    CURSE("CX", Halo.CURSE);

    public final String glyphs;
    public final Halo halo;

    RuneEffectType(String glyphs, Halo halo) {
        this.glyphs = glyphs;
        this.halo = halo;
    }

    public boolean isStat() {
        return this.ordinal() <= SPD.ordinal();
    }
}
