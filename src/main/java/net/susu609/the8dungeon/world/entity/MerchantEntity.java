package net.susu609.the8dungeon.world.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.jetbrains.annotations.NotNull;

/**
 * Neutral dungeon merchant. Stands still
 * behind the counter, only looks around.
 * Cannot be hurt, pushed or affected by
 * effects. Right click: sell screen.
 * Never has a room_<id> tag, so it never
 * starts room combat.
 */
public class MerchantEntity extends PathfinderMob {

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
                new LookAtPlayerGoal(this,
                        Player.class, 8F));
        goalSelector.addGoal(2,
                new RandomLookAroundGoal(this));
    }

    @Override
    protected @NotNull InteractionResult mobInteract(
            @NotNull Player player,
            @NotNull InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp)
            NetworkHooks.openScreen(sp,
                    new SimpleMenuProvider(
                            (id, inv, p) ->
                                    new ShopSellMenu(id,
                                            inv, this),
                            Component.translatable(
                                    "entity.susu609.merchant")),
                    buf -> buf.writeVarInt(getId()));
        return InteractionResult.sidedSuccess(
                level().isClientSide);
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
