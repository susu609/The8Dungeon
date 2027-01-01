package net.susu609.the8dungeon.world.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.world.entity.ai.Charger;
import net.susu609.the8dungeon.world.entity.ai.DashGoal;
import net.susu609.the8dungeon.world.entity.ai.DashSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Boss phòng BOSS: zombie to 10%, 100 máu, giáp xích + kiếm sắt, có chiêu dash.
 */
public class GraveKnight extends Zombie implements Charger {
    public static final float SCALE = 1.1F;
    private static final EntityDataAccessor<Boolean> DATA_CHARGING =
            SynchedEntityData.defineId(GraveKnight.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean>
            DATA_COUNTERING =
            SynchedEntityData.defineId(
                    GraveKnight.class,
                    EntityDataSerializers.BOOLEAN);
    private static final int MERCY_TICKS = 40;
    private DashGoal<GraveKnight> dash;
    private int noMeleeUntil;
    /**
     * Thanh máu boss như Wither; chỉ gửi cho
     * người chơi khi AI đã bật.
     */
    private final ServerBossEvent bossEvent =
            new ServerBossEvent(
                    getDisplayName(),
                    BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.PROGRESS);

    public GraveKnight(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        // No gear here: the constructor also
        // runs when loading from NBT, which
        // then restores the saved gear.
    }

    /**
     * Chainmail + iron sword, badly worn.
     * Called once at generation: by
     * RoomMob.equip (rooms) or finalizeSpawn
     * (summon / spawn egg).
     */
    public void equipGear() {
        RoomMob.wear(this, EquipmentSlot.HEAD,
                Items.CHAINMAIL_HELMET);
        RoomMob.wear(this, EquipmentSlot.CHEST,
                Items.CHAINMAIL_CHESTPLATE);
        RoomMob.wear(this, EquipmentSlot.LEGS,
                Items.CHAINMAIL_LEGGINGS);
        RoomMob.wear(this, EquipmentSlot.FEET,
                Items.CHAINMAIL_BOOTS);
        RoomMob.wear(this,
                EquipmentSlot.MAINHAND,
                Items.IRON_SWORD);
        for (EquipmentSlot s :
                EquipmentSlot.values())
            setGuaranteedDrop(s);
    }

    /**
     * Zombie.finalizeSpawn may add random
     * gear/pickup; replace it with ours.
     */
    @Override
    protected void populateDefaultEquipmentSlots(
            @NotNull RandomSource random,
            @NotNull DifficultyInstance difficulty) {
        equipGear();
    }

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.MAX_HEALTH, 100.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);   // boss khó bị đẩy
    }

    @Override
    public void onDashHit() {
        noMeleeUntil = tickCount + MERCY_TICKS;
    }

    @Override
    public boolean doHurtTarget(@NotNull Entity target) {
        if (tickCount < noMeleeUntil) return false;
        return super.doHurtTarget(target);
    }

    /**
     * A player swung a direct melee attack at
     * this knight (server side, from
     * AttackEntityEvent). Provokes an early
     * dash while winding up. Damage itself
     * (Burn, Poison, arrows, environment)
     * never provokes; see CombatEvent.
     */
    public void onPlayerAttack() {
        if (level().isClientSide) return;
        if (isCharging() && dash != null)
            dash.provoke();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        dash = new DashGoal<>(this, DashSettings.KNIGHT);
        goalSelector.addGoal(1, dash);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_CHARGING, false);
        this.entityData.define(DATA_COUNTERING,
                false);
    }

    @Override
    public boolean isCharging() {
        return entityData.get(DATA_CHARGING);
    }

    @Override
    public void setCharging(boolean b) {
        entityData.set(DATA_CHARGING, b);
    }

    /**
     * Hit while winding up: the dash comes
     * sooner.
     */
    @Override
    public boolean isCountering() {
        return entityData.get(DATA_COUNTERING);
    }

    @Override
    public void setCountering(
            boolean countering) {
        entityData.set(DATA_COUNTERING,
                countering);
    }

    @Override
    protected boolean isSunSensitive() {
        return false;   // không cháy nắng
    }

    @Override
    public boolean isBaby() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;   // không biến thành drowned
    }

    @Override
    public void startSeenByPlayer(
            @NotNull ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isNoAi())
            bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(
            @NotNull ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(
            @Nullable Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        bossEvent.setProgress(
                getHealth() / getMaxHealth());
        if (isNoAi()) {                       // AI tắt: ẩn thanh
            bossEvent.removeAllPlayers();
        } else {                              // AI bật: hiện cho người chơi đang thấy boss
            for (ServerPlayer p :
                    ((net.minecraft.server.level.ServerLevel) level()).players())
                if (!bossEvent.getPlayers()
                        .contains(p) &&
                        p.distanceToSqr(this) <
                                64 * 64)
                    bossEvent.addPlayer(p);
        }
    }
}
