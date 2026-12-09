package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class ChestEntity extends PropEntity {
    private long lootSeed;
    private static final Vec3 SIZE =
            new Vec3(14 / 16.0, 15 / 16.0,
                    14 / 16.0);

    private static final EntityDataAccessor<Boolean>
            DATA_OPEN =
            SynchedEntityData.defineId(
                    ChestEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    public final AnimationState openState =
            new AnimationState();

    public ChestEntity(
            EntityType<? extends PropEntity> type,
            Level level) {
        super(type, level);
    }

    @Override
    protected Vec3 size() {
        return SIZE;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OPEN,
                false);
    }

    public boolean isOpen() {
        return this.entityData.get(DATA_OPEN);
    }

    public void setOpen(boolean open) {
        this.entityData.set(DATA_OPEN, open);
    }

    @Override
    public @NotNull InteractionResult interact(
            @NotNull Player player,
            @NotNull InteractionHand hand) {

        if (isOpen()) {
            return InteractionResult.PASS;
        }

        if (!level().isClientSide) {
            setOpen(true);
        }

        return InteractionResult.sidedSuccess(
                level().isClientSide
        );
    }

    @Override
    public void onSyncedDataUpdated(
            @NotNull EntityDataAccessor<?> key) {

        super.onSyncedDataUpdated(key);

        if (openState == null) return;

        if (DATA_OPEN.equals(key) &&
                level().isClientSide) {
            if (isOpen()) {
                openState.start(tickCount);
            } else {
                openState.stop();
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(
            CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Open", isOpen());
    }

    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setOpen(tag.getBoolean("Open"));
    }
}