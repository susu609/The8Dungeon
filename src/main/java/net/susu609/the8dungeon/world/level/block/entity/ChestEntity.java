package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.ChestRewards;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Reward chest prop (not a container).
 * <p>
 * Lifecycle (server authoritative):
 * CLOSED -> right click -> rewards rolled
 * once and stored as pending -> OPENING
 * (lid animation, 10 ticks) -> rewards
 * ejected at tick 5 -> OPENED forever.
 * <p>
 * Saved: state, loot seed (+ whether it
 * was assigned), variant, opening progress
 * and the pending rewards, so an unload
 * during OPENING resumes without a reroll.
 */
public class ChestEntity extends PropEntity
        implements ChestVisual {
    public static final int EJECT_TICK = 5;
    public static final int OPEN_TICKS = 10;
    private static final EntityDataAccessor<Byte>
            DATA_STATE =
            SynchedEntityData.defineId(
                    ChestEntity.class,
                    EntityDataSerializers.BYTE);
    private static final Vec3 SIZE =
            new Vec3(14 / 16.0, 15 / 16.0,
                    14 / 16.0);
    public final AnimationState openState =
            new AnimationState();
    private final List<ItemStack> pending =
            new ArrayList<>();
    private long lootSeed;
    /**
     * A zero seed is valid: this flag, not
     * the value, says "assigned".
     */
    private boolean hasSeed;
    private Variant variant = Variant.NATURAL;
    private int openTicks;

    public ChestEntity(
            EntityType<? extends PropEntity> type,
            Level level) {
        super(type, level);
    }

    private static <E extends Enum<E>> E parse(
            Class<E> type, String name, E def) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return def;
        }
    }


    public State state() {
        int i = this.entityData.get(DATA_STATE);
        State[] all = State.values();
        return i >= 0 && i < all.length ?
                all[i] : State.CLOSED;
    }

    private void setState(State s) {
        this.entityData.set(DATA_STATE,
                (byte) s.ordinal());
    }


    /**
     * Assigned once at creation.
     */
    public void setLoot(long seed,
                        Variant variant) {
        this.lootSeed = seed;
        this.hasSeed = true;
        this.variant = variant;
    }

    public boolean hasLootSeed() {
        return hasSeed;
    }

    public long lootSeed() {
        return lootSeed;
    }

    public Variant variant() {
        return variant;
    }

    public List<ItemStack> pendingRewards() {
        return List.copyOf(pending);
    }

    public int openTicks() {
        return openTicks;
    }

    /**
     * Server only. The first accepted call
     * wins; any later one (same tick or not)
     * sees state != CLOSED and does nothing.
     * Returns true when this call opened it.
     */
    public boolean open(ServerPlayer player) {
        if (state() != State.CLOSED ||
                !(level() instanceof ServerLevel level))
            return false;
        if (!hasSeed)
            setLoot(ChestRewards.fallbackSeed(
                            level,
                            blockPosition()),
                    variant);
        pending.clear();
        pending.addAll(ChestRewards.roll(level,
                lootSeed, variant,
                ChestRewards.luckOf(player)));
        openTicks = 0;
        setState(State.OPENING);
        level.playSound(null, getX(), getY(),
                getZ(), SoundEvents.CHEST_OPEN,
                SoundSource.BLOCKS, 0.5F,
                level.random.nextFloat() *
                        0.1F + 0.9F);
        return true;
    }

    /**
     * Spawns pending rewards; a stack that
     * fails to spawn stays pending and is
     * retried next tick (never rerolled).
     */
    private void ejectPending() {
        if (pending.isEmpty()) return;
        Vec3 top = new Vec3(getX(),
                getY() + SIZE.y + 0.1, getZ());
        List<ItemStack> left =
                new ArrayList<>();
        int total = pending.size();
        for (int i = 0; i < total; i++) {
            ItemStack stack = pending.get(i);
            ItemEntity e =
                    new ItemEntity(level(),
                            top.x, top.y, top.z,
                            stack.copy());
            e.setDeltaMovement(
                    ChestRewards.ejectVelocity(
                            lootSeed, i, total,
                            getYRot()));
            e.setPickUpDelay(
                    ChestRewards.PICKUP_DELAY);
            if (!level().addFreshEntity(e))
                left.add(stack);
        }
        pending.clear();
        pending.addAll(left);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE,
                (byte) State.CLOSED.ordinal());
    }

    @Override
    protected Vec3 size() {
        return SIZE;
    }

    /**
     * Lid not closed (OPENING or OPENED).
     */
    @Override
    public boolean isOpen() {
        return state() != State.CLOSED;
    }

    @Override
    public AnimationState getOpenAnimationState() {
        return this.openState;
    }

    @Override
    public @NotNull InteractionResult interact(
            @NotNull Player player,
            @NotNull InteractionHand hand) {
        if (isOpen())
            return InteractionResult.PASS;
        if (level().isClientSide)
            return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            open(sp);
        return InteractionResult.CONSUME;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide ||
                state() != State.OPENING)
            return;
        openTicks++;
        if (openTicks >= EJECT_TICK)
            ejectPending();
        if (openTicks >= OPEN_TICKS &&
                pending.isEmpty())
            setState(State.OPENED);
    }

    @Override
    public void onSyncedDataUpdated(
            @NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (openState == null ||
                !DATA_STATE.equals(key) ||
                !level().isClientSide) return;
        // Animate only a live CLOSED ->
        // OPENING change. A chest first seen as
        // OPENED (late tracking, rejoin) is
        // drawn in its final pose by the model.
        if (state() == State.OPENING)
            openState.startIfStopped(tickCount);
        else if (state() == State.CLOSED)
            openState.stop();
    }

    @Override
    protected void addAdditionalSaveData(
            CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("ChestState",
                state().name());
        tag.putBoolean("Open",
                isOpen());     // legacy readers
        if (hasSeed)
            tag.putLong("LootSeed", lootSeed);
        tag.putString("Variant",
                variant.name());
        tag.putInt("OpenTicks", openTicks);
        ListTag list = new ListTag();
        for (ItemStack s : pending)
            list.add(s.save(new CompoundTag()));
        tag.put("Pending", list);
    }

    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        State s;
        if (tag.contains("ChestState",
                Tag.TAG_STRING)) s =
                parse(State.class,
                        tag.getString(
                                "ChestState"),
                        State.CLOSED);
        else                                  // old save: boolean only
            s = tag.getBoolean("Open") ?
                    State.OPENED : State.CLOSED;
        hasSeed = tag.contains("LootSeed",
                Tag.TAG_LONG);
        lootSeed = hasSeed ?
                tag.getLong("LootSeed") : 0L;
        variant = parse(Variant.class,
                tag.getString("Variant"),
                Variant.NATURAL);
        openTicks = tag.getInt("OpenTicks");
        pending.clear();
        ListTag list = tag.getList("Pending",
                Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack st = ItemStack.of(
                    list.getCompound(i));
            if (!st.isEmpty()) pending.add(st);
        }
        setState(s);
    }

    public enum State {CLOSED, OPENING, OPENED}

    /**
     * Natural = 2-3 rolls, BONUS = 3-4.
     */
    public enum Variant {NATURAL, BONUS}
}
