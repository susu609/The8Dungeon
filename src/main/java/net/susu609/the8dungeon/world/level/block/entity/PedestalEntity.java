package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.util.UUID;

/**
 * Bệ đỡ giữ id Rune (nguồn thật).
 * ItemDisplay phía trên chỉ để nhìn.
 * Chuột phải vào bệ -> Rune vào danh sách
 * Rune của người chơi, Display biến mất.
 */
public class PedestalEntity extends PropEntity {
    public static final String DISPLAY_TAG =
            "susu609_rune_display";
    private String runeId = "";
    private UUID displayId;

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
        Display.ItemDisplay d =
                EntityType.ITEM_DISPLAY.create(
                        level);
        if (d == null) return;
        // Setter của Display là private
        // trong 1.20.1 -> nạp qua NBT, đúng
        // định dạng lệnh /summon.
        CompoundTag tag = d.saveWithoutId(
                new CompoundTag());
        tag.put("item", RuneItem.of(
                        ModItemsRegistry.RUNE.get(), id)
                .save(new CompoundTag()));
        tag.putString("billboard", "vertical");
        tag.putString("item_display", "fixed");
        d.load(tag);
        d.setPos(getX(),
                getY() + getBbHeight() + 0.55,
                getZ());
        d.addTag(DISPLAY_TAG);
        level.addFreshEntity(d);
        this.displayId = d.getUUID();
    }

    @Override
    public InteractionResult interact(
            Player player,
            InteractionHand hand) {
        if (runeId.isEmpty() || hand !=
                InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp &&
                level() instanceof ServerLevel sl) {
            if (RuneRegistry.get(runeId) !=
                    null)
                PlayerRunes.add(sp, runeId);
            if (displayId != null) {
                Entity d =
                        sl.getEntity(displayId);
                if (d != null) d.discard();
            }
            runeId = "";
            displayId = null;
            sl.playSound(null, blockPosition(),
                    SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1F,
                    1.2F);
        }
        return InteractionResult.sidedSuccess(
                level().isClientSide);
    }

    @Override
    protected void addAdditionalSaveData(
            CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Rune", runeId);
        if (displayId != null)
            tag.putUUID("RuneDisplay",
                    displayId);
    }

    @Override
    protected void readAdditionalSaveData(
            CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        runeId = tag.getString("Rune");
        displayId = tag.hasUUID("RuneDisplay") ?
                tag.getUUID("RuneDisplay") :
                null;
    }
}
