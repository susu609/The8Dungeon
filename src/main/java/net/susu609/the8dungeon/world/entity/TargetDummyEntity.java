package net.susu609.the8dungeon.world.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import org.jetbrains.annotations.NotNull;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TargetDummyEntity
        extends PathfinderMob {

    public static final int DAMAGE_LIFETIME =
            20;

    private static final EntityDataAccessor<CompoundTag>
            DAMAGE_HISTORY =
            SynchedEntityData.defineId(
                    TargetDummyEntity.class,
                    EntityDataSerializers.COMPOUND_TAG);

    public final AnimationState
            hurtAnimationState =
            new AnimationState();

    private int hurtAnimationTick;
    private int damageSequence;

    public TargetDummyEntity(
            EntityType<?
                    extends PathfinderMob> type,
            Level level) {

        super(type, level);
        setNoAi(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH,
                        1024.0)
                .add(Attributes.MOVEMENT_SPEED,
                        0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        1.0);
    }

    @SubscribeEvent(
            priority = EventPriority.LOWEST)
    public static void onDummyDamage(
            LivingDamageEvent event) {
        if (!(event.getEntity() instanceof TargetDummyEntity dummy))
            return;

        if (dummy.level().isClientSide) return;

        float damage = event.getAmount();

        if (damage > 0.0F) {
            dummy.addDamageNumber(damage);
        }

        event.setCanceled(true);
    }

    private void addDamageNumber(float damage) {
        CompoundTag data =
                entityData.get(DAMAGE_HISTORY)
                        .copy();

        ListTag history = data.getList("Hits",
                Tag.TAG_COMPOUND);

        long now = level().getGameTime();

        history.removeIf(tag -> now -
                ((CompoundTag) tag).getLong(
                        "Time") >=
                DAMAGE_LIFETIME);

        CompoundTag hit = new CompoundTag();
        hit.putFloat("Damage", damage);
        hit.putLong("Time", now);
        hit.putInt("Sequence",
                ++damageSequence);

        history.add(hit);

        while (history.size() > 32) {
            history.remove(0);
        }

        data.put("Hits", history);
        entityData.set(DAMAGE_HISTORY, data);
    }

    public ListTag getDamageHistory() {
        return entityData.get(DAMAGE_HISTORY)
                .getList("Hits",
                        Tag.TAG_COMPOUND);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();

        entityData.define(DAMAGE_HISTORY,
                new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(
            @NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);

        if (DAMAGE_HISTORY.equals(key) &&
                level().isClientSide) {
            ListTag hits = getDamageHistory();

            if (!hits.isEmpty()) {
                long time = hits.getCompound(
                                hits.size() - 1)
                        .getLong("Time");

                if (level().getGameTime() -
                        time < 12) {
                    hurtAnimationState.start(
                            tickCount);
                    hurtAnimationTick =
                            tickCount;
                }
            }
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide) {
            if (tickCount - hurtAnimationTick >=
                    12) {
                hurtAnimationState.stop();
            }
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(
            double distance) {
        return false;
    }
}