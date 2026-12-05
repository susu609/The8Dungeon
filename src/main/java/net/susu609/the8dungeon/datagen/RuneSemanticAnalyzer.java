package net.susu609.the8dungeon.datagen;

import net.susu609.the8dungeon.rune.RuneDefinition;

/**
 * Chuyển RuneDefinition thành công thức hình
 * ảnh. Thay cho việc chọn tay trong HTML:
 * - effect  -> glyph mặc định + Halo   (bảng
 * EFFECTS)
 * - mode    -> archetype, layout, dấu
 * (bảng MODES)
 * - glyphs  -> override đã duyệt        (như
 * STARTERS)
 * - id      -> seed ổn định (không dùng tên
 * dịch)
 * Không đọc lambda/bytecode/tooltip, không
 * dùng AI.
 */
public final class RuneSemanticAnalyzer {
    private RuneSemanticAnalyzer() {
    }

    public static RuneVisualSpec analyze(
            RuneDefinition d) {
        String glyphs = d.glyphs() != null ?
                d.glyphs() : d.effect().glyphs;
        return RuneVisualSpec.of(d.id(), glyphs,
                d.effect(), d.mode());
    }
}
