package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.dungeon.ChestRewards;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import net.susu609.the8dungeon.world.level.block.entity.ChestVisual;

import java.util.List;

public class JammedChestEntity
        extends EventPropEntity
        implements ChestVisual {
    private static final EntityDataAccessor<Boolean>
            DATA_OPEN =
            SynchedEntityData.defineId(
                    JammedChestEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    private final AnimationState openState =
            new AnimationState();

    public JammedChestEntity(
            EntityType<?
                    extends EventPropEntity> type,
            Level level) {
        super(type, level);
    }

    private void dropRewards(
            ServerPlayer player) {

        if (!(level() instanceof ServerLevel level)) {
            return;
        }

        long rewardSeed =
                eventRandom(
                        "reward").nextLong();

        List<ItemStack> rewards =
                ChestRewards.roll(
                        level,
                        rewardSeed,
                        ChestEntity.Variant.BONUS,
                        ChestRewards.luckOf(
                                player)
                );

        for (int i = 0; i < rewards.size();
             i++) {

            ItemEntity item = new ItemEntity(
                    level,
                    getX(),
                    getY() + getBbHeight() +
                            0.1,
                    getZ(),
                    rewards.get(i)
            );

            item.setDeltaMovement(
                    ChestRewards.ejectVelocity(
                            rewardSeed,
                            i,
                            rewards.size(),
                            getYRot()
                    )
            );

            item.setPickUpDelay(
                    ChestRewards.PICKUP_DELAY
            );

            level.addFreshEntity(item);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();

        this.entityData.define(DATA_OPEN,
                false);
    }

    @Override
    public boolean isOpen() {
        return this.entityData.get(DATA_OPEN);
    }

    @Override
    public AnimationState getOpenAnimationState() {
        return this.openState;
    }

    @Override
    public List<EventChoice> choices() {
        return List.of(
                new EventChoice(
                        "force_open",
                        ModAttributesRegistry.STR.get(),
                        0.45,
                        0.05
                ),
                new EventChoice(
                        "pick_lock",
                        ModAttributesRegistry.DEX.get(),
                        0.60,
                        0.04
                )
        );
    }

    @Override
    public String eventTitle() {
        return "Jammed Chest";
    }

    @Override
    protected void applyResult(
            ServerPlayer player,
            EventChoice choice,
            EventResult result) {

        if (result == EventResult.SUCCESS) {

            dropRewards(player);

            player.displayClientMessage(
                    Component.literal(
                            "Chest unlocked!"),
                    false
            );
            this.entityData.set(DATA_OPEN,
                    true);
            return;
        }

        switch (choice.id()) {

            case "force_open" -> {

                player.hurt(
                        player.damageSources()
                                .generic(),
                        2.0F
                );
            }

            case "pick_lock" -> {
                // No additional damage.
            }
        }

        player.displayClientMessage(
                Component.literal(
                        "Failed to open chest" +
                                "."),
                false
        );
    }

    @Override
    protected void addAdditionalSaveData(
            CompoundTag tag) {
        super.addAdditionalSaveData(tag);

        tag.putBoolean("LidOpen", isOpen());
    }

    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {
        super.readAdditionalSaveData(tag);

        this.entityData.set(
                DATA_OPEN,
                tag.getBoolean("LidOpen")
        );
    }
}