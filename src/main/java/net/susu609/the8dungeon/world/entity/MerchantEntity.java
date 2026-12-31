package net.susu609.the8dungeon.world.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import net.susu609.the8dungeon.dungeon.DungeonShop;
import net.susu609.the8dungeon.world.entity.ai.MerchantPitchGoal;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Neutral dungeon merchant. Stands still
 * behind the counter, greets visitors and
 * talks about the goods.
 * Cannot be hurt, pushed or affected by
 * effects. Right click: trading.
 * Never has a room_<id> tag, so it never
 * starts room combat.
 */
public class MerchantEntity extends PathfinderMob {
    /** Every topic has this many lines. */
    public static final int LINES = 3;
    private static final int SPEECH_TICKS = 90;
    private static final EntityDataAccessor<
            Optional<Component>> SPEECH =
            SynchedEntityData.defineId(
                    MerchantEntity.class,
                    EntityDataSerializers
                            .OPTIONAL_COMPONENT);
    private int speechLeft;

    public MerchantEntity(
            EntityType<? extends PathfinderMob> type,
            Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder
    createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        1);
    }

    // Look goals only: no wander, no attack.
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1,
                new MerchantPitchGoal(this));
        goalSelector.addGoal(2,
                new LookAtPlayerGoal(this,
                        Player.class, 8F));
        goalSelector.addGoal(3,
                new RandomLookAroundGoal(this));
    }

    @Override
    protected @NotNull InteractionResult mobInteract(
            @NotNull Player player,
            @NotNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp)
            openTrade(sp);
        return InteractionResult.sidedSuccess(
                level().isClientSide);
    }

    private void openTrade(ServerPlayer player) {
        DungeonShop.Stock found = DungeonShop
                .stockAt(player.serverLevel(),
                        blockPosition());
        DungeonShop.Stock stock = found != null ?
                found : new DungeonShop.Stock("",
                List.of());
        NetworkHooks.openScreen(player,
                new SimpleMenuProvider(
                        (id, inv, p) ->
                                new ShopSellMenu(id,
                                        inv, this,
                                        stock.key(),
                                        stock.offers()),
                        Component.translatable(
                                "entity.susu609.merchant")),
                buf -> ShopSellMenu.writeOpening(buf,
                        this, stock.key(),
                        stock.offers()));
    }

    /** The merchant of the same shop room. */
    public static @Nullable MerchantEntity nearest(
            Entity near) {
        if (near instanceof MerchantEntity m)
            return m;
        return near.level().getEntitiesOfClass(
                        MerchantEntity.class,
                        near.getBoundingBox()
                                .inflate(16, 4, 16))
                .stream().min(Comparator
                        .comparingDouble(
                                near::distanceToSqr))
                .orElse(null);
    }

    /** Speech bubble for a few seconds: one of
     * the lines shop.susu609.say.(topic).1..3 */
    public void say(String topic, Object... args) {
        int line = 1 + random.nextInt(LINES);
        entityData.set(SPEECH, Optional.of(
                Component.translatable(
                        "shop.susu609.say." + topic +
                                "." + line, args)));
        speechLeft = SPEECH_TICKS;
        playSound(SoundEvents.VILLAGER_TRADE,
                0.6F, 0.95F +
                        random.nextFloat() * 0.1F);
    }

    /** What the bubble shows now. */
    public Optional<Component> speech() {
        return entityData.get(SPEECH);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SPEECH, Optional.empty());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (speechLeft > 0 && --speechLeft == 0)
            entityData.set(SPEECH, Optional.empty());
    }

    @Override
    public boolean hurt(@NotNull DamageSource s,
                        float amount) {
        // /kill still works (bypasses
        // invulnerability).
        return s.is(net.minecraft.tags
                .DamageTypeTags.BYPASSES_INVULNERABILITY)
                && super.hurt(s, amount);
    }

    @Override
    public boolean canBeAffected(
            @NotNull MobEffectInstance e) {
        return e.getEffect().isBeneficial();
    }

    @Override
    public void knockback(double strength,
                          double x, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(@NotNull Entity e) {
    }

    @Override
    public boolean removeWhenFarAway(
            double dist) {
        return false;
    }

    @Override
    public boolean canBeLeashed(
            @NotNull Player p) {
        return false;
    }
}
