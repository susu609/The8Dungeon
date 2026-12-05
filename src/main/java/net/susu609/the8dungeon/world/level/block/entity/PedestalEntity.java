package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.PlayerRunes;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.util.UUID;

/**
 * Bệ đỡ giữ id Rune (nguồn thật).
 * ItemDisplay phía trên chỉ để nhìn.
 * Chuột TRÁI vào Rune (hitbox là một
 * Interaction entity vô hình) -> Rune vào
 * danh sách của người chơi.
 */
public class PedestalEntity extends PropEntity {
    public static final String DISPLAY_TAG =
            "susu609_rune_display";
    private String runeId = "";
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
        Display.ItemDisplay d =
                EntityType.ITEM_DISPLAY.create(level);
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
        // bắt chuột trái.
        Interaction hit =
                EntityType.INTERACTION.create(level);
        if (hit == null) return;
        CompoundTag h = hit.saveWithoutId(
                new CompoundTag());
        h.putFloat("width", 0.7F);
        h.putFloat("height", 0.8F);
        hit.load(h);
        hit.setPos(getX(),
                getY() + getBbHeight() + 0.15
                , getZ());
        hit.addTag(DISPLAY_TAG);
        level.addFreshEntity(hit);
        this.hitboxId = hit.getUUID();
    }

    /** Gọi khi người chơi đánh (chuột trái)
     * vào Interaction của bệ này. */
    public void takeRune(ServerPlayer player) {
        if (runeId.isEmpty() ||
                !(level() instanceof ServerLevel sl))
            return;
        PlayerRunes.AddResult result =
                PlayerRunes.add(player, runeId);
        if (result !=
                PlayerRunes.AddResult.ADDED) {
            // Chỉ tiêu thụ khi nhận thành
            // công: trùng hoặc id lạ -> Rune
            // vẫn nằm trên bệ.
            player.displayClientMessage(
                    Component.literal(result ==
                            PlayerRunes.AddResult.DUPLICATE
                            ?
                            "Bạn đã có Rune " +
                                    "này" :
                            "Rune không hợp " +
                                    "lệ: " +
                                    runeId),
                    true);
            return;
        }
        for (UUID id : new UUID[]{displayId,
                hitboxId}) {
            Entity e = id == null ? null :
                    sl.getEntity(id);
            if (e != null) e.discard();
        }
        runeId = "";
        displayId = hitboxId = null;
        sl.playSound(null, blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 1F, 1.2F);
    }

    public boolean ownsHitbox(UUID id) {
        return id.equals(hitboxId); }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Rune", runeId);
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
        displayId = tag.hasUUID("RuneDisplay") ?
                tag.getUUID("RuneDisplay") :
                null;
        hitboxId = tag.hasUUID("RuneHitbox") ?
                tag.getUUID("RuneHitbox") :
                null;
    }
}
