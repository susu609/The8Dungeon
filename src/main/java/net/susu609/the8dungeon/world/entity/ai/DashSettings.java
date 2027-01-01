package net.susu609.the8dungeon.world.entity.ai;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Số liệu chiêu dash; counterAim,
 * counterLock = NGẮM và KHOÁ của đòn phản
 * (bị đánh lúc gồng); mỗi quái một bộ. Đơn
 * vị của aim..counterLock: lượt tick của goal;
 * vanilla chỉ tick goal 2 game tick một lần,
 * nên 10 lượt = 1 giây.
 */
public record DashSettings(int aim, int lock, int dash, int recover,
                           int counterAim,
                           int counterLock,
                           int cooldown,
                           int jitter,
                           float chance,
                           // ◄ mới
                           double speed, float damage, double minDist, double maxDist, SoundEvent sound) {
    // KNIGHT: cooldown 80..140 tick, sau đó mỗi tick 4% (~1,25s) mới lao
    public static final DashSettings KNIGHT =
            new DashSettings(12, 6, 8, 20, 3,
                    3, 80,
                    60, 0.04F, 0.9, 8F, 4, 12,
                    SoundEvents.RAVAGER_ROAR);
}