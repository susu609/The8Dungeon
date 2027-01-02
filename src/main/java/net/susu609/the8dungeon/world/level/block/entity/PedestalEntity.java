package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Bệ đỡ giữ id Rune (nguồn thật).
 * ItemDisplay phía trên chỉ để nhìn.
 * Chuột PHẢI vào Rune (hitbox là một
 * Interaction entity vô hình) -> Rune vào
 * danh sách của người chơi.
 */
public class PedestalEntity extends PropEntity {
    public static final String DISPLAY_TAG =
            "susu609_rune_display";
    /**
     * Name of the hitbox of a Relic.
     */
    public static final String RELIC_KEY =
            "boss.susu609.reward.choose";
    private String runeId = "";
    /**
     * A Relic of the boss; never together
     * with a Rune.
     */
    private ItemStack relic = ItemStack.EMPTY;
    private UUID displayId, hitboxId;

    public PedestalEntity(EntityType<? extends PropEntity> type, Level level) {
        super(type, level);
    }

    /**
     * Đặt Rune lên bệ và tạo ItemDisplay
     * billboard VERTICAL (chỉ xoay quanh
     * trục đứng, luôn quay về người chơi).
     */
    public void placeRune(ServerLevel level,
                          String id) {
        this.runeId = id;
        show(level, RuneItem.of(
                ModItemsRegistry.RUNE.get(),
                id));
    }

    /**
     * The boss reward: BossReward decides
     * who may take it.
     */
    public void placeRelic(ServerLevel level,
                           ItemStack stack) {
        removeVisuals(level);
        relic = stack.copy();
        show(level, relic);
        // Synced to clients, unlike tags:
        // ShopOfferOverlay reads it.
        Entity hit = hitboxId == null ? null :
                level.getEntity(hitboxId);
        if (hit != null) hit.setCustomName(
                Component.translatable(
                        RELIC_KEY));
    }

    public void clearRelic(ServerLevel level) {
        removeVisuals(level);
        relic = ItemStack.EMPTY;
        displayId = hitboxId = null;
    }

    public ItemStack relic() {
        return relic;
    }

    /**
     * Item above the pedestal and the hitbox
     * around it.
     */
    private void show(ServerLevel level,
                      ItemStack stack) {
        Display.ItemDisplay d =
                EntityType.ITEM_DISPLAY.create(level);
        if (d == null) return;
        // Setter của Display là private
        // trong 1.20.1 -> nạp qua NBT, đúng
        // định dạng lệnh /summon.
        CompoundTag tag = d.saveWithoutId(
                new CompoundTag());
        tag.put("item",
                stack.save(new CompoundTag()));
        tag.putString("billboard", "vertical");
        tag.putString("item_display", "fixed");
        CompoundTag light =
                new CompoundTag();
        // sáng trong đêm: bỏ qua ánh sáng
        // môi trường
        light.putInt("sky", 15);
        light.putInt("block", 15);
        tag.put("brightness", light);
        d.load(tag);
        d.setPos(getX(),
                getY() + getBbHeight() + 0.55
                , getZ());
        d.addTag(DISPLAY_TAG);
        level.addFreshEntity(d);
        this.displayId = d.getUUID();

        // Display không có hitbox -> thêm
        // Interaction vô hình cùng chỗ để
        // bắt chuột phải. response=true:
        // client vung tay khi tương tác.
        Interaction hit =
                EntityType.INTERACTION.create(level);
        if (hit == null) return;
        CompoundTag h = hit.saveWithoutId(
                new CompoundTag());
        h.putFloat("width", 0.7F);
        h.putFloat("height", 0.8F);
        h.putBoolean("response", true);
        hit.load(h);
        hit.setPos(getX(),
                getY() + getBbHeight() + 0.15
                , getZ());
        hit.addTag(DISPLAY_TAG);
        level.addFreshEntity(hit);
        this.hitboxId = hit.getUUID();
    }

    public enum PickupResult {
        ADDED, DUPLICATE, INVALID, COOLDOWN,
        EMPTY
    }

    /** Gọi khi người chơi chuột phải vào
     * Interaction của bệ này. */
    public PickupResult takeRune(
            ServerPlayer player) {
        return takeRune(player,
                PlayerRunes.isCoop(player));
    }

    /**
     * Thứ tự: hợp lệ/trùng -> cooldown ->
     * thêm. Chỉ nhận thành công mới xoá
     * display và (Co-op) bắt đầu cooldown.
     */
    public PickupResult takeRune(
            ServerPlayer player, boolean coop) {
        if (runeId.isEmpty() ||
                !(level() instanceof ServerLevel sl))
            return PickupResult.EMPTY;
        PlayerRunes.AddResult check =
                PlayerRunes.check(player, runeId);
        if (check == PlayerRunes.AddResult.ADDED
                && coop) {
            int left =
                    PlayerRunes.cooldownLeft(player);
            if (left > 0) {
                player.displayClientMessage(
                        Component.translatable(
                                "rune.susu609.pickup.cooldown",
                                (left + 19) / 20),
                        true);
                return PickupResult.COOLDOWN;
            }
        }
        PlayerRunes.AddResult result =
                check == PlayerRunes.AddResult.ADDED
                        ? PlayerRunes.add(player,
                        runeId) : check;
        if (result !=
                PlayerRunes.AddResult.ADDED) {
            // Trùng hoặc id lạ -> Rune vẫn
            // nằm trên bệ, không cooldown.
            player.displayClientMessage(
                    result ==
                            PlayerRunes.AddResult.DUPLICATE
                            ? Component.translatable(
                            "rune.susu609.pickup.owned")
                            : Component.translatable(
                            "rune.susu609.pickup.invalid",
                            runeId),
                    true);
            return result ==
                    PlayerRunes.AddResult.DUPLICATE
                    ? PickupResult.DUPLICATE
                    : PickupResult.INVALID;
        }
        if (coop) PlayerRunes.startCooldown(player);
        removeVisuals(sl);
        runeId = "";
        displayId = hitboxId = null;
        sl.playSound(null, blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 1F, 1.2F);
        return PickupResult.ADDED;
    }

    /** Another Rune in place of the shown
     * one (Dice 6). */
    public void changeRune(ServerLevel level,
                           String id) {
        removeVisuals(level);
        placeRune(level, id);
    }

    /**
     * The hitbox of the shown item, null if
     * the pedestal is empty. Found by place:
     * clients do not know its id.
     */
    public @Nullable Interaction shownHitbox() {
        return level().getEntitiesOfClass(
                        Interaction.class,
                        getBoundingBox()
                                .expandTowards(0,
                                        0.5, 0))
                .stream().findFirst()
                .orElse(null);
    }

    /**
     * A right click on the pedestal counts as
     * one on the shown item.
     */
    @Override
    public @NotNull InteractionResult interact(
            @NotNull Player player,
            @NotNull InteractionHand hand) {
        Interaction shown = shownHitbox();
        if (shown == null)
            return InteractionResult.PASS;
        if (hand == InteractionHand.MAIN_HAND &&
                player instanceof ServerPlayer p)
            RunePickupHandler.pickup(p, shown);
        return InteractionResult.sidedSuccess(
                level().isClientSide);
    }

    private void removeVisuals(
            ServerLevel level) {
        for (UUID id : new UUID[]{displayId,
                hitboxId}) {
            Entity e = id == null ? null :
                    level.getEntity(id);
            if (e != null) e.discard();
        }
    }

    public String runeId() { return runeId; }

    public UUID hitboxId() { return hitboxId; }

    public boolean ownsHitbox(UUID id) {
        return id.equals(hitboxId); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Rune", runeId);
        if (!relic.isEmpty()) tag.put("Relic",
                relic.save(new CompoundTag()));
        if (displayId != null)
            tag.putUUID("RuneDisplay",
                    displayId);
        if (hitboxId != null)
            tag.putUUID("RuneHitbox", hitboxId);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        runeId = tag.getString("Rune");
        relic = ItemStack.of(
                tag.getCompound("Relic"));
        displayId = tag.hasUUID("RuneDisplay") ?
                tag.getUUID("RuneDisplay") :
                null;
        hitboxId = tag.hasUUID("RuneHitbox") ?
                tag.getUUID("RuneHitbox") :
                null;
    }

    @Override
    public boolean isPushable() {   // fixed
        // in place, keeps rune display aligned
        return false;
    }
}
