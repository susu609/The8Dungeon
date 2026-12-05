package net.susu609.the8dungeon.datagen;

import net.susu609.the8dungeon.rune.Halo;
import net.susu609.the8dungeon.rune.RuneEffectType;
import net.susu609.the8dungeon.rune.RuneMode;

/**
 * Công thức hình ảnh của một Rune, tương
 * đương trạng thái form HTML sau
 * generateSemantic():
 * letters, aura (halo), archetype, layout, 4
 * dấu và seed "the8dungeon-&lt;id&gt;".
 */
public record RuneVisualSpec(String id,
                             String letters,
                             Halo halo,
                             RuneEffectType effect,
                             RuneMode mode,
                             String seed) {

    public static RuneVisualSpec of(String id,
                                    String glyphs,
                                    RuneEffectType effect,
                                    RuneMode mode) {
        return new RuneVisualSpec(id,
                letters(glyphs), effect.halo,
                effect, mode,
                "the8dungeon-" + id);
    }

    /**
     * Như letters() trong HTML: in hoa, bỏ
     * ký tự ngoài A-Z, tối đa 3, rỗng thì "A".
     */
    static String letters(String raw) {
        String s = raw.toUpperCase(
                        java.util.Locale.ROOT)
                .replaceAll("[^A-Z]", "");
        if (s.length() > 3) s = s.substring(0
                , 3);
        return s.isEmpty() ? "A" : s;
    }
}
