package net.susu609.the8dungeon.world.entity.ai;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Chiêu lao (dash) dùng chung cho mọi quái biết "gồng" (Charger).
 * <p>
 * Dòng thời gian, t đếm TĂNG từ 0 mỗi tick:
 * <pre>
 *   Bị đánh lúc gồng (ĐÒN PHẢN): cắt ngắn NGẮM còn counterAim, KHOÁ còn counterLock.
 *   0 ──── aim ──── aim+lock ──── +dash ──── +recover
 *   NGẮM     │  KHOÁ    │    LAO     │   NGHỈ    │ xong → stop() → cooldown
 *   xoay theo│ đứng sững│ chạy thẳng │ đứng thở  │
 *            │ = né đi  │ không lái  │ = đánh đi │
 * </pre>
 * Cờ MOVE + LOOK: trong suốt 4 pha, goal đi bộ / tấn công thường KHÔNG chen vào được.
 */
public class DashGoal<T extends PathfinderMob & Charger> extends Goal {
    private static final float TURN_SPEED = 30F;
            // độ mỗi tick khi NGẮM
    private final T mob;
    private final DashSettings s;
    private int cooldown;   // tick còn phải chờ trước lần dash sau (đếm lùi trong canUse)
    private int t;          // tick đã trôi qua kể từ start()
    private int lockAt, dashAt, restAt;
            // lúc bắt đầu KHOÁ, LAO, NGHỈ;
            // đòn phản kéo chúng lại gần
    private Vec3 dir;       // hướng lao, chỉ trục ngang (y = 0), độ dài 1

    public DashGoal(T mob, DashSettings settings) {
        this.mob = mob;
        this.s = settings;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /**
     * Vector hướng → góc yaw kiểu Minecraft (0 = nam, 90 = tây, 180 = bắc).
     */
    private static float yawOf(Vec3 d) {
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    // ───────────── Khi nào được bắt đầu ─────────────

    /**
     * Forge hỏi mỗi tick: "giờ dash được chưa?"
     */
    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = mob.getTarget();
        return target != null && mob.hasLineOfSight(target);   // thấy người chơi là được
    }

    // ───────────── Bắt đầu / kết thúc ─────────────

    @Override
    public void start() {
        t = 0;
        schedule(s.aim(), s.lock());
        dir = mob.getLookAngle()      // hướng boss đang nhìn, độ dài 1, có cả trục y (nhìn lên/xuống)
                .multiply(1, 0, 1)    // bỏ trục y → không lao lên trời hay cắm xuống đất
                .normalize();         // bỏ y xong thì độ dài < 1 → đưa về lại 1
        mob.getNavigation().stop();                     // huỷ đường đi đang có, đứng lại
        mob.setCharging(true);                          // client thấy → giơ tay (GraveKnightModel)
        mob.playSound(s.sound(), 1F, 1.4F);             // âm thanh báo hiệu
    }

    /**
     * Hết 4 pha thì dừng.
     */
    @Override
    public boolean canContinueToUse() {
        return t < restAt + s.recover();
    }

    /**
     * Chạy khi hết pha HOẶC bị ngắt giữa chừng (quái chết, mất mục tiêu...).
     */
    @Override
    public void stop() {
        mob.setCountering(false);
        mob.setCharging(false);                         // luôn hạ tay, kể cả khi bị ngắt giữa pha NGẮM
        cooldown = s.cooldown();
    }

    // ───────────── Mỗi tick: chọn pha theo t ─────────────

    @Override
    public void tick() {
        t++;
        LivingEntity target = mob.getTarget();

        if (t <= lockAt) {                                       // NGẮM: còn xoay theo người chơi
            stand();
            if (target != null) {
                mob.getLookControl().setLookAt(target, 30F, 30F);
                aimAt(target);
            }
            smoke();
        } else if (t <= dashAt) {                                // KHOÁ: hướng đã chốt, đứng sững
            stand();
            face(yawOf(
                    dir));                                    // thân + đầu nhìn đúng hướng sẽ lao
            smoke();
        } else if (t <= restAt) {                                // LAO: không bẻ lái
            if (mob.horizontalCollision) {
                t = restAt;
                stand();
                return;
            }   // đâm tường: sang pha NGHỈ ngay
            mob.setCountering(false);
            mob.setCharging(false);                              // hạ tay khi bắt đầu chạy
            mob.setDeltaMovement(dir.x * s.speed(), mob.getDeltaMovement().y, dir.z * s.speed());
            hitAround();
        } else {                                                 // NGHỈ: đứng thở, chờ bị phản công
            stand();
        }
    }

    // ───────────── Các khối nhỏ ─────────────

    /**
     * Khói dưới chân trong lúc gồng: dấu hiệu thứ hai (ngoài giơ tay) cho người chơi biết sắp lao.
     */
    private void smoke() {
        if (!(mob.level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.1, mob.getZ(), 3, 0.3, 0, 0.3, 0.02);
    }

    /**
     * Gây sát thương cho ai bị quái đâm trúng trong lúc LAO.
     */
    private void hitAround() {
        AABB box = mob.getBoundingBox().inflate(0.3);
        for (LivingEntity hit : mob.level()
                .getEntitiesOfClass(LivingEntity.class, box, other -> other != mob)) {
            if (hit.hurt(mob.damageSources().mobAttack(mob), s.damage())) {
                hit.knockback(1.2, -dir.x, -dir.z);
                mob.onDashHit();
                t = restAt;
                return;   // thoát vòng lặp, tránh gọi lại khi trúng nhiều mục tiêu
            }
        }
    }

    /**
     * Bị đánh trong lúc NGẮM: lao sớm hơn,
     * nhưng vẫn báo trước. Còn ngắm theo mục
     * tiêu thêm
     * counterAim, rồi KHOÁ trong counterLock
     * . Đã KHOÁ thì hướng giữ nguyên, không
     * ngắm lại.
     */
    public void provoke() {
        if (t <= 0 || t >= lockAt ||
                mob.isCountering())
            return;   // chỉ khi còn đang
        // ngắm, một lần
        int aimEnd = Math.min(lockAt,
                t + s.counterAim());
        schedule(aimEnd, s.counterLock());
        mob.setCountering(
                true);                          // client thấy → rùng mình (GraveKnightModel)
        mob.playSound(
                SoundEvents.ARMOR_EQUIP_CHAIN,
                1.5F, 0.7F);
    }

    private void schedule(int lockAt,
                          int lock) {
        this.lockAt = lockAt;
        dashAt = lockAt + lock;
        restAt = dashAt + s.dash();
    }

    /**
     * Hướng lao và thân quay theo mục tiêu,
     * để người chơi thấy nó đang nhắm vào đâu.
     */
    private void aimAt(LivingEntity target) {
        Vec3 to = target.position()
                .subtract(mob.position())
                .multiply(1, 0, 1);
        if (to.lengthSqr() < 1.0E-4)
            return;              // đứng
        // chồng lên nhau: giữ hướng cũ
        dir = to.normalize();
        face(Mth.approachDegrees(mob.getYRot(),
                yawOf(dir), TURN_SPEED));
    }

    private void face(float yaw) {
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    /**
     * Giữ quái đứng yên theo phương ngang; vẫn để trọng lực (y) hoạt động.
     */
    private void stand() {
        mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
    }
}
