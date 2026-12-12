package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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

import java.util.ArrayList;
import java.util.List;

public class JammedChestEntity
        extends EventPropEntity
        implements ChestVisual {
    private final List<ItemStack> pending =
            new ArrayList<>();

    private int openTicks;
    private long rewardSeed;
    public enum LidState {
        CLOSED,
        OPENING,
        OPENED
    }
    private static final EntityDataAccessor<Byte>
            DATA_LID_STATE =
            SynchedEntityData.defineId(
                    JammedChestEntity.class,
                    EntityDataSerializers.BYTE
            );
    public LidState lidState() {

        int id = entityData.get(DATA_LID_STATE);

        LidState[] states = LidState.values();

        return id >= 0 && id < states.length
                ? states[id]
                : LidState.CLOSED;
    }
    private void setLidState(LidState state) {

        if (level().isClientSide) return;

        entityData.set(
                DATA_LID_STATE,
                (byte) state.ordinal()
        );
    }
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
    private void prepareRewards(ServerPlayer player) {

        if (!(level() instanceof ServerLevel level)) {
            return;
        }

        rewardSeed =
                eventRandom("reward").nextLong();

        pending.clear();

        pending.addAll(
                ChestRewards.roll(
                        level,
                        rewardSeed,
                        ChestEntity.Variant.BONUS,
                        ChestRewards.luckOf(player)
                )
        );

        openTicks = 0;

        setLidState(LidState.OPENING);
    }
    private void ejectPending() {

        int total = pending.size();

        List<ItemStack> remaining =
                new ArrayList<>();

        for (int i = 0; i < total; i++) {

            ItemStack stack = pending.get(i);

            ItemEntity item = new ItemEntity(
                    level(),
                    getX(),
                    getY() + getBbHeight() + 0.1,
                    getZ(),
                    stack.copy()
            );

            item.setDeltaMovement(
                    ChestRewards.ejectVelocity(
                            rewardSeed,
                            i,
                            total,
                            getYRot()
                    )
            );

            item.setPickUpDelay(
                    ChestRewards.PICKUP_DELAY
            );

            if (!level().addFreshEntity(item)) {
                remaining.add(stack);
            }
        }

        pending.clear();
        pending.addAll(remaining);
    }
    @Override
    public void tick() {

        super.tick();

        if (level().isClientSide
                || lidState() != LidState.OPENING) {
            return;
        }

        openTicks++;

        if (openTicks >= ChestEntity.EJECT_TICK) {
            ejectPending();
        }

        if (openTicks >= ChestEntity.OPEN_TICKS
                && pending.isEmpty()) {

            setLidState(LidState.OPENED);
        }
    }
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();

        this.entityData.define(
                DATA_LID_STATE,
                (byte) LidState.CLOSED.ordinal()
        );
    }

    @Override
    public boolean isOpen() {
        return lidState() != LidState.CLOSED;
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

            prepareRewards(player);
            player.displayClientMessage(
                    Component.literal(
                            "Chest unlocked!"),
                    false
            );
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

        tag.putString("LidState", lidState().name());
        tag.putInt("OpenTicks", openTicks);
        tag.putLong("RewardSeed", rewardSeed);

        ListTag items = new ListTag();

        for (ItemStack stack : pending) {
            items.add(stack.save(new CompoundTag()));
        }

        tag.put("Pending", items);
    }
    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {

        super.readAdditionalSaveData(tag);

        openTicks = tag.getInt("OpenTicks");
        rewardSeed = tag.getLong("RewardSeed");

        pending.clear();

        ListTag items = tag.getList(
                "Pending",
                Tag.TAG_COMPOUND
        );

        for (int i = 0; i < items.size(); i++) {

            ItemStack stack =
                    ItemStack.of(items.getCompound(i));

            if (!stack.isEmpty()) {
                pending.add(stack);
            }
        }

        LidState lid;

        if (tag.contains("LidState", Tag.TAG_STRING)) {

            try {
                lid = LidState.valueOf(
                        tag.getString("LidState")
                );
            } catch (IllegalArgumentException e) {
                lid = LidState.CLOSED;
            }

        } else {

            lid = tag.getBoolean("LidOpen")
                    ? LidState.OPENED
                    : LidState.CLOSED;
        }

        if (!pending.isEmpty()) {
            lid = LidState.OPENING;
        }

        setLidState(lid);
    }
}