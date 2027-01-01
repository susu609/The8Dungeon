package net.susu609.the8dungeon.world.entity.ai;

/**
 * Quái có pha "gồng" trước chiêu; client đọc để diễn cử động báo hiệu.
 */
public interface Charger {
    boolean isCharging();

    void setCharging(boolean charging);

    boolean isCountering();

    /**
     * Bị đánh trong lúc gồng: sắp lao sớm.
     * Client đọc để diễn cử động cảnh báo.
     */
    void setCountering(boolean countering);

    default void onDashHit() {
    }      // mặc định không làm gì; boss nào cần thì override

}
