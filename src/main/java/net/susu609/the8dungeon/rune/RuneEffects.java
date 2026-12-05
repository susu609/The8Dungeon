package net.susu609.the8dungeon.rune;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Áp hiệu ứng gameplay của Rune, đọc từ
 * RuneDefinition (effect + mode + params).
 * Chỉ cài những gì dữ liệu đã đủ rõ:
 * - STAT + BOOST: +flat + floor(stat trước
 * bonus Rune × percent), transient modifier,
 * tính lại khi cần.
 * - REDUCTION + LOW_SELF: giảm percent sát
 * thương nhận khi máu &lt; threshold.
 * - HEAL + KILL: hồi amount máu khi hạ quái.
 * Tổ hợp khác: ghi log cảnh báo, KHÔNG đoán
 * (ví dụ Momentum: chưa có luật mất cộng dồn).
 * Trùng Rune: mỗi id chỉ tính MỘT lần (chưa
 * có luật cộng dồn bản sao).
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RuneEffects {
    private RuneEffects() {
    }

    private static Set<RuneDefinition> owned(
            Player p) {
        Set<RuneDefinition> out =
                new LinkedHashSet<>();
        for (String id : PlayerRunes.get(p)) {
            RuneDefinition d =
                    RuneRegistry.get(id);
            if (d != null) out.add(d);
        }
        return out;
    }

    private static UUID modifierId(
            String runeId) {
        return UUID.nameUUIDFromBytes(
                (Susu609Mod.MODID + ":rune/" +
                        runeId).getBytes(
                        StandardCharsets.UTF_8));
    }

    private static Attribute attribute(
            RuneEffectType e) {
        return switch (e) {
            case STR ->
                    ModAttributesRegistry.STR.get();
            case DEX ->
                    ModAttributesRegistry.DEX.get();
            case CON ->
                    ModAttributesRegistry.CON.get();
            case INT ->
                    ModAttributesRegistry.INT.get();
            case SPD ->
                    ModAttributesRegistry.SPD.get();
            case CHA ->
                    ModAttributesRegistry.CHA.get();
            case LCK ->
                    ModAttributesRegistry.LCK.get();
            default -> null;
        };
    }

    /**
     * Gỡ hết modifier Rune rồi cài lại theo
     * danh sách hiện tại. Gọi khi nhặt, đăng
     * nhập, hồi sinh.
     */
    public static void refresh(ServerPlayer p) {
        List<RuneDefinition> all =
                List.copyOf(RuneRegistry.all());
        for (RuneDefinition d : all) {
            Attribute a = attribute(d.effect());
            AttributeInstance inst =
                    a == null ? null :
                            p.getAttribute(a);
            if (inst != null)
                inst.removeModifier(
                        modifierId(d.id()));
        }
        for (RuneDefinition d : owned(p)) {
            if (d.effect().isStat() &&
                    d.mode() ==
                            RuneMode.BOOST) {
                AttributeInstance inst =
                        p.getAttribute(
                                attribute(
                                        d.effect()));
                if (inst == null) continue;
                double before =
                        inst.getValue();   //
                // đã gỡ modifier Rune ở trên
                // -> "stat trước bonus Rune"
                double bonus = d.params()
                        .getOrDefault("flat",
                                0.0)
                        + Math.floor(before *
                        d.params().getOrDefault(
                                "percent",
                                0.0));
                inst.addTransientModifier(
                        new AttributeModifier(
                                modifierId(
                                        d.id()),
                                "rune " +
                                        d.id(),
                                bonus,
                                AttributeModifier.Operation.ADDITION));
            } else if (!supported(d)) {
                Susu609Mod.LOGGER.warn(
                        "Rune '{}' ({} + {}) " +
                                "chưa có luật" +
                                " gameplay, " +
                                "bỏ qua",
                        d.id(), d.effect(),
                        d.mode());
            }
        }
    }

    private static boolean supported(
            RuneDefinition d) {
        return (d.effect() ==
                RuneEffectType.REDUCTION &&
                d.mode() == RuneMode.LOW_SELF)
                || (d.effect() ==
                RuneEffectType.HEAL &&
                d.mode() == RuneMode.KILL);
    }

    // ----- Last Stand: giảm sát thương nhận
    // khi máu thấp -----
    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onHurt(
            LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p))
            return;
        for (RuneDefinition d : owned(p))
            if (d.effect() ==
                    RuneEffectType.REDUCTION &&
                    d.mode() ==
                            RuneMode.LOW_SELF
                    && p.getHealth() <
                    p.getMaxHealth() *
                            d.params()
                                    .getOrDefault(
                                            "threshold",
                                            0.0))
                e.setAmount(
                        (float) (e.getAmount() *
                                (1 - d.params()
                                        .getOrDefault(
                                                "percent",
                                                0.0))));
    }

    // ----- Harvest: hồi máu khi hạ quái -----
    @SubscribeEvent
    public static void onKill(
            LivingDeathEvent e) {
        if (!(e.getSource()
                .getEntity() instanceof ServerPlayer p) ||
                e.getEntity() == p) return;
        for (RuneDefinition d : owned(p))
            if (d.effect() ==
                    RuneEffectType.HEAL &&
                    d.mode() == RuneMode.KILL)
                p.heal(d.params()
                        .getOrDefault("amount",
                                0.0)
                        .floatValue());
    }

    // Transient modifier mất khi đăng nhập
    // lại/hồi sinh -> cài lại.
    @SubscribeEvent
    public static void onLogin(
            PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            refresh(p);
    }

    @SubscribeEvent
    public static void onRespawn(
            PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            refresh(p);
    }
}
