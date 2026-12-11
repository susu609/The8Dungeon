package net.susu609.the8dungeon.world.level.block.entity.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundOpenEventPacket;
import net.susu609.the8dungeon.network.EventChoiceView;
import net.susu609.the8dungeon.world.WorldRandom;
import net.susu609.the8dungeon.world.level.block.entity.PropEntity;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public abstract class EventPropEntity
        extends PropEntity {
    private static final EntityDataAccessor<Byte>
            DATA_EVENT_STATE =
            SynchedEntityData.defineId(
                    EventPropEntity.class,
                    EntityDataSerializers.BYTE);
    private long eventSeed;
    private boolean hasSeed;

    public EventPropEntity(
            EntityType<? extends PropEntity> type,
            Level level) {
        super(type, level);
    }

    public abstract List<EventChoice> choices();

    public abstract String eventTitle();

    public final EventResolution resolveChoice(
            ServerPlayer player,
            String choiceId) {

        if (level().isClientSide
                || player.level() != level()
                || player.isSpectator()
                || !player.isAlive()) {

            return EventResolution.INVALID_PLAYER;
        }

        if (!isAlive()) {
            return EventResolution.INVALID_ENTITY;
        }

        if (player.distanceToSqr(this) > 25.0
                ||
                !player.hasLineOfSight(this)) {

            return EventResolution.OUT_OF_RANGE;
        }

        if (state() != State.AVAILABLE) {
            return EventResolution.ALREADY_RESOLVED;
        }

        if (!hasEventSeed()) {
            return EventResolution.MISSING_SEED;
        }

        EventChoice choice =
                findChoice(choiceId);

        if (choice == null) {
            return EventResolution.INVALID_CHOICE;
        }

        double chance = choice.chance(player);

        if (!beginResolution()) {
            return EventResolution.ALREADY_RESOLVED;
        }

        boolean success =
                eventRandom(
                        "resolution").chance(
                        chance);

        EventResult result = success
                ? EventResult.SUCCESS
                : EventResult.FAILURE;

        applyResult(player, choice, result);

        finishResolution();

        return success
                ? EventResolution.SUCCESS
                : EventResolution.FAILURE;
    }

    private EventChoice findChoice(String id) {

        for (EventChoice choice : choices()) {

            if (choice.id().equals(id)) {
                return choice;
            }
        }

        return null;
    }

    protected abstract void applyResult(
            ServerPlayer player,
            EventChoice choice,
            EventResult result
    );

    public long eventSeed() {
        return this.eventSeed;
    }

    public boolean hasEventSeed() {
        return this.hasSeed;
    }

    public void setEventSeed(long seed) {
        if (level().isClientSide || hasSeed) {
            return;
        }

        this.eventSeed = seed;
        this.hasSeed = true;
    }

    protected WorldRandom eventRandom(
            String stream) {
        if (level().isClientSide || !hasSeed) {
            throw new IllegalStateException(
                    "Event RNG is not available"
            );
        }

        return new WorldRandom(eventSeed)
                .fork(stream);
    }

    public State state() {
        int id = this.entityData.get(
                DATA_EVENT_STATE);
        State[] states = State.values();

        return id >= 0 && id < states.length
                ? states[id]
                : State.RESOLVED;
    }

    protected void setState(State state) {
        if (level().isClientSide) return;

        this.entityData.set(
                DATA_EVENT_STATE,
                (byte) state.ordinal()
        );
    }

    protected boolean beginResolution() {
        if (level().isClientSide ||
                state() != State.AVAILABLE) {
            return false;
        }

        setState(State.RESOLVING);
        return true;
    }

    protected void finishResolution() {
        if (state() == State.RESOLVING) {
            setState(State.RESOLVED);
        }
    }

    @Override
    public @NotNull InteractionResult interact(
            @NotNull Player player,
            @NotNull InteractionHand hand) {

        if (hand != InteractionHand.MAIN_HAND
                || state() != State.AVAILABLE
                || player.isSpectator()) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer sp) {

            List<EventChoiceView> views =
                    choices().stream()
                            .map(choice -> new EventChoiceView(
                                    choice.id(),
                                    choice.chance(
                                            sp)
                            ))
                            .toList();

            Susu609Mod.PACKET_HANDLER.send(
                    PacketDistributor.PLAYER.with(
                            () -> sp),
                    new ClientboundOpenEventPacket(
                            getId(),
                            eventTitle(),
                            views
                    )
            );
        }

        return InteractionResult.sidedSuccess(
                level().isClientSide
        );
    }

    @Override
    protected void addAdditionalSaveData(
            CompoundTag tag) {
        super.addAdditionalSaveData(tag);

        tag.putString("EventState",
                state().name());
        if (hasSeed) {
            tag.putLong("EventSeed", eventSeed);
        }
    }

    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {
        super.readAdditionalSaveData(tag);

        if (tag.contains("EventState")) {
            try {
                setState(State.valueOf(
                        tag.getString(
                                "EventState")
                ));
            } catch (
                    IllegalArgumentException e) {
                setState(State.RESOLVED);
            }
        }
        hasSeed = tag.contains("EventSeed");
        eventSeed = tag.getLong("EventSeed");
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();

        this.entityData.define(DATA_EVENT_STATE,
                (byte) State.AVAILABLE.ordinal());
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    public enum State {
        AVAILABLE, RESOLVING, RESOLVED
    }

}
