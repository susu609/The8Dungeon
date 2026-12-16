package net.susu609.the8dungeon.rune;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.dungeon.RoomTag;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Áp hiệu ứng gameplay của Rune, đọc từ
 * RuneDefinition (effect + mode + params +
 * roundDown), không theo id.
 * <p>
 * Stat BOOST (7 Rune stat):
 *   StatWithoutRune = giá trị attribute tính
 *   như vanilla nhưng BỎ mọi modifier Rune
 *   (vẫn giữ Trait...).
 *   Bonus = flat + round(StatWithoutRune ×
 *   percent)   (roundDown -> floor)
 *   Mỗi Rune một modifier ADDITION, UUID cố
 *   định "susu609:rune/&lt;id&gt;" (khác
 *   "susu609:trait/...").
 *   Nhiều Rune cùng stat: mỗi bonus đều tính
 *   từ cùng StatWithoutRune (không lãi kép).
 * Ngoài ra: REDUCTION+LOW_SELF (Last Stand),
 * HEAL+KILL (Harvest). Tổ hợp khác chưa có
 * luật -> không làm gì.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RuneEffects {
    private static final String PREFIX =
            Susu609Mod.MODID + ":rune/";
    /**
     * Người chơi đã có lệnh refresh trong
     * hàng đợi (gộp nhiều thay đổi stat
     * trong 1 tick thành 1 lần).
     */
    private static final Set<UUID> PENDING =
            new HashSet<>();

    private static final Map<ServerPlayer,
            Integer>
            COMBAT_ROOMS = new WeakHashMap<>();

    private static final Map<
            ServerPlayer, Map<String, Integer>>
            COMBAT_STACKS = new WeakHashMap<>();

    /**
     * Đang refresh -> mixin bỏ qua thay đổi
     * do chính ta gây ra (chống tái nhập).
     */
    private static boolean refreshing;

    private RuneEffects() {
    }

    public static UUID modifierId(
            String runeId) {
        return UUID.nameUUIDFromBytes(
                (PREFIX + runeId).getBytes(
                        StandardCharsets.UTF_8));
    }

    private static boolean validateCombat(
            ServerPlayer p) {

        if (!p.isAlive() ||
                !DungeonView.isPlaying(p)) {
            resetCombat(p);
            return false;
        }

        DungeonView view =
                DungeonView.of(p.serverLevel());

        if (view == null) {
            resetCombat(p);
            return false;
        }

        DungeonLayout.Room room =
                view.roomAtChunk(
                        p.chunkPosition().x,
                        p.chunkPosition().z
                );

        if (room == null ||
                view.data().state(room.id())
                        != RoomState.COMBAT) {
            resetCombat(p);
            return false;
        }

        Integer previous = COMBAT_ROOMS.get(p);

        if (!Objects.equals(previous,
                room.id())) {
            resetCombat(p);
            COMBAT_ROOMS.put(p, room.id());
        }

        return true;
    }


    private static @Nullable Attribute attribute(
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
            case LCK -> ModAttributesRegistry.LCK.get();
            default -> null;
        };
    }

    private static boolean isRuneModifier(
            AttributeModifier m) {
        return m.getName().startsWith(PREFIX);
    }

    /**
     * Giá trị attribute như
     * AttributeInstance.calculateValue()
     * nhưng bỏ qua modifier Rune.
     */
    public static double statWithoutRune(
            AttributeInstance inst) {
        double v = inst.getBaseValue();
        for (AttributeModifier m :
                inst.getModifiers(
                Operation.ADDITION))
            if (!isRuneModifier(m))
                v += m.getAmount();
        double base = v;
        for (AttributeModifier m :
                inst.getModifiers(
                Operation.MULTIPLY_BASE))
            if (!isRuneModifier(m))
                v += base * m.getAmount();
        for (AttributeModifier m :
                inst.getModifiers(
                Operation.MULTIPLY_TOTAL))
            if (!isRuneModifier(m))
                v *= 1 + m.getAmount();
        return inst.getAttribute()
                .sanitizeValue(v);
    }

    /**
     * Hệ số mà một modifier ADDITION bị nhân
     * lên bởi các MULTIPLY_* hiện có (để
     * FinalStat = StatWithoutRune + Bonus).
     */
    private static double additionFactor(
            AttributeInstance inst) {
        double base = 1, total = 1;
        for (AttributeModifier m :
                inst.getModifiers(
                Operation.MULTIPLY_BASE))
            if (!isRuneModifier(m))
                base += m.getAmount();
        for (AttributeModifier m :
                inst.getModifiers(
                Operation.MULTIPLY_TOTAL))
            if (!isRuneModifier(m))
                total *= 1 + m.getAmount();
        return base * total;
    }

    public static double bonus(RuneDefinition d,
                               double statWithoutRune) {
        double raw = statWithoutRune *
                d.params()
                        .getOrDefault("percent",
                                0.0);
        // ĐOÁN: roundDown=false -> làm tròn
        // thường (chưa có Rune nào dùng).
        return d.params()
                .getOrDefault("flat", 0.0) +
                (d.roundDown() ?
                        Math.floor(raw) :
                        Math.round(raw));
    }

    /**
     * Đồng bộ modifier Rune trên MỘT
     * attribute với danh sách Rune mong muốn
     * . Idempotent: gọi lại không đổi gì.
     * Chỉ đụng modifier có tên
     * "susu609:rune/..."; chỉ thay khi giá
     * trị khác. Trả về true nếu có thay đổi.
     */
    public static boolean syncAttribute(
            AttributeInstance inst,
            List<RuneDefinition> wanted) {
        boolean changed = false;
        Map<UUID, RuneDefinition> want =
                new LinkedHashMap<>();
        for (RuneDefinition d : wanted)
            want.put(modifierId(d.id()), d);
        for (Operation op : Operation.values())
            for (AttributeModifier m :
                    List.copyOf(
                    inst.getModifiers(op)))
                if (isRuneModifier(m) &&
                        (!want.containsKey(
                                m.getId()) ||
                                op !=
                                        Operation.ADDITION)) {
                    inst.removeModifier(
                            m.getId());
                    changed = true;
                }
        double without = statWithoutRune(inst),
                factor = additionFactor(inst);
        for (Map.Entry<UUID, RuneDefinition> e : want.entrySet()) {
            double amount = factor == 0 ? 0 :
                    bonus(e.getValue(),
                            without) / factor;
            AttributeModifier cur =
                    inst.getModifier(
                            e.getKey());
            if (cur != null &&
                    cur.getAmount() == amount)
                continue;
            if (cur != null)
                inst.removeModifier(e.getKey());
            inst.addTransientModifier(
                    new AttributeModifier(
                            e.getKey(), PREFIX +
                            e.getValue().id(),
                            amount,
                            Operation.ADDITION));
            changed = true;
        }
        return changed;
    }

    private static void syncResourceModifier(
            ServerPlayer p,
            Attribute attribute,
            RuneEffectType effect) {

        AttributeInstance inst =
                p.getAttribute(attribute);

        if (inst == null) return;

        double multiplier =
                passiveMultiplier(p, effect,
                        false);

        double amount = multiplier - 1.0D;

        String id = "resource/" + effect.name();

        UUID uuid = modifierId(id);

        AttributeModifier current =
                inst.getModifier(uuid);

        if (current != null
                && current.getAmount() == amount
                && current.getOperation()
                == Operation.MULTIPLY_TOTAL) {
            return;
        }

        if (current != null) {
            inst.removeModifier(uuid);
        }

        if (amount != 0.0D) {
            inst.addTransientModifier(
                    new AttributeModifier(
                            uuid,
                            PREFIX + id,
                            amount,
                            Operation.MULTIPLY_TOTAL
                    )
            );
        }
    }

    /** Tính lại toàn bộ hiệu ứng stat của
     * người chơi, rồi cập nhật
     * HP/mana/stamina. Chỉ chạy server. */
    public static void refresh(ServerPlayer p) {
        PENDING.remove(p.getUUID());
        if (p.level().isClientSide() ||
                p.isRemoved()) return;
        Map<Attribute, List<RuneDefinition>>
                byStat = new LinkedHashMap<>();
        for (RuneEffectType e :
                RuneEffectType.values())
            if (attribute(e) != null)
                byStat.put(attribute(e),
                        new ArrayList<>());
        for (RuneDefinition d :
                PlayerRunes.owned(
                p))
            if (d.effect().isStat() &&
                    d.mode() == RuneMode.BOOST)
                byStat.get(
                                attribute(d.effect()))
                        .add(d);
        boolean changed = false;
        refreshing = true;
        try {
            for (Map.Entry<Attribute,
                    List<RuneDefinition>> e :
                    byStat.entrySet()) {
                AttributeInstance inst =
                        p.getAttribute(
                                e.getKey());
                if (inst != null) changed |=
                        syncAttribute(inst,
                                e.getValue());
            }
            syncResourceModifier(
                    p,
                    ModAttributesRegistry.STAMINA_REGEN.get(),
                    RuneEffectType.STAMINA_REGEN
            );

            syncResourceModifier(
                    p,
                    ModAttributesRegistry.MANA_REGEN.get(),
                    RuneEffectType.MANA_REGEN
            );
        } finally {
            refreshing = false;
        }
        if (changed)
            DerivedStatHandler.updateDerivedStats(p);   // stat đã ổn định -> HP, mana, stamina
    }

    /**
     * Gọi từ ModAttributeMap khi STR..LCK
     * đổi (Trait, debug...). Bỏ qua thay đổi
     * do refresh gây ra;
     * gộp nhiều thay đổi trong cùng tick
     * thành một lần refresh ở tick sau.
     * Không thể lặp vô hạn: Bonus chỉ phụ
     * thuộc StatWithoutRune (đã bỏ modifier
     * Rune), nên refresh lần 2 không đổi gì.
     */
    public static void onStatChanged(
            LivingEntity entity) {
        if (refreshing ||
                !(entity instanceof ServerPlayer p))
            return;
        if (PENDING.add(p.getUUID()))
            Susu609Mod.queueServerWork(0,
                    () -> refresh(p));
    }

    private static void applyDefense(
            ServerPlayer p, LivingHurtEvent e) {

        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() !=
                    RuneEffectType.REDUCTION)
                continue;

            double threshold = d.params()
                    .getOrDefault("threshold",
                            0.0);

            boolean active = switch (d.mode()) {
                case PASSIVE -> true;

                case LOW_SELF -> p.getHealth() <
                        p.getMaxHealth() *
                                threshold;

                default -> false;
            };

            if (!active) continue;

            double percent = d.params()
                    .getOrDefault("percent",
                            0.0);

            e.setAmount((float) (
                    e.getAmount() *
                            (1 - percent)));
        }
    }

    private static boolean isDirectAttack(
            DamageSource source) {

        return source.is(
                DamageTypes.PLAYER_ATTACK)
                && source.getDirectEntity()
                instanceof ServerPlayer;
    }

    private static void applyOffense(
            ServerPlayer p, LivingHurtEvent e) {

        LivingEntity target = e.getEntity();

        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() !=
                    RuneEffectType.DAMAGE)
                continue;

            double percent = d.params()
                    .getOrDefault("percent",
                            0.0);

            if (d.mode() ==
                    RuneMode.LOW_ENEMY) {

                double threshold = d.params()
                        .getOrDefault(
                                "threshold",
                                0.0);

                if (target.getHealth()
                        <
                        target.getMaxHealth() *
                                threshold) {

                    e.setAmount((float) (
                            e.getAmount() * (1 +
                                    percent)));
                }
            }
            if (d.mode() == RuneMode.STACKING
                    && isCombatHit(p, target)) {

                int stacks =
                        getStacks(p, d.id());

                e.setAmount((float) (
                        e.getAmount()
                                * (1 + percent *
                                stacks)));
            }
        }
    }

    public static int getStacks(
            ServerPlayer p, String runeId) {

        if (!validateCombat(p))
            return 0;

        Map<String, Integer> stacks =
                COMBAT_STACKS.get(p);

        return stacks == null
                ? 0
                :
                stacks.getOrDefault(runeId, 0);
    }

    private static void addStack(
            ServerPlayer p, RuneDefinition d) {

        int max = d.params()
                .getOrDefault("max", 1.0)
                .intValue();

        Map<String, Integer> stacks =
                COMBAT_STACKS.computeIfAbsent(
                        p,
                        key -> new HashMap<>());

        stacks.compute(d.id(), (id, old) ->
                Math.min(max, old == null ? 1 :
                        old + 1));
    }

    public static void resetCombat(
            ServerPlayer p) {
        COMBAT_STACKS.remove(p);
        COMBAT_ROOMS.remove(p);
    }

    public static void resetRuneStacks(
            ServerPlayer p, String runeId) {

        Map<String, Integer> stacks =
                COMBAT_STACKS.get(p);

        if (stacks != null) {
            stacks.remove(runeId);
        }
    }
    public static boolean isCombatHit(
            ServerPlayer p,
            LivingEntity target) {

        if (!DungeonView.isPlaying(p))
            return false;

        if (p.level() != target.level())
            return false;

        DungeonView view =
                DungeonView.of(p.serverLevel());

        if (view == null) return false;

        DungeonLayout.Room room =
                view.roomAtChunk(
                        p.chunkPosition().x,
                        p.chunkPosition().z);

        if (room == null) return false;

        if (view.data().state(room.id())
                != RoomState.COMBAT)
            return false;

        Integer targetRoom =
                RoomTag.roomIdOf(target);

        return targetRoom != null
                && targetRoom == room.id();
    }

    public static void onValidHit(
            ServerPlayer p,
            LivingEntity target) {

        if (!validateCombat(p))
            return;

        if (!isCombatHit(p, target))
            return;

        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {

            if (d.effect() ==
                    RuneEffectType.DAMAGE
                    && d.mode() ==
                    RuneMode.STACKING
                    && d.params().getOrDefault(
                    "per_combat", 0.0) == 1.0) {

                addStack(p, d);
            }
        }
    }

    private static void applyHealing(
            ServerPlayer p, RuneMode mode) {

        if (!p.isAlive()) return;

        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {

            if (d.effect() !=
                    RuneEffectType.HEAL
                    || d.mode() != mode)
                continue;

            double flat = d.params()
                    .getOrDefault("amount",
                            0.0);

            double percent = d.params()
                    .getOrDefault("percent",
                            0.0);

            float amount = (float) (
                    flat + p.getMaxHealth() *
                            percent
            );

            if (Float.isFinite(amount) &&
                    amount > 0)
                p.heal(amount);
        }
    }

    public static double passiveMultiplier(
            LivingEntity entity,
            RuneEffectType effect,
            boolean reduction) {

        if (!(entity instanceof ServerPlayer p))
            return 1.0D;

        double multiplier = 1.0D;

        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {

            if (d.effect() != effect)
                continue;

            if (d.mode() != RuneMode.PASSIVE)
                continue;

            double percent = d.params()
                    .getOrDefault("percent",
                            0.0);

            multiplier *= reduction
                    ?
                    Math.max(0.0, 1.0 - percent)
                    : 1.0 + percent;
        }

        return multiplier;
    }

    public static void onRoomClear(
            ServerPlayer p) {
        applyHealing(p, RuneMode.ROOM_CLEAR);
    }


    // Transient modifier mất khi đăng nhập
    // lại/hồi sinh -> cài lại (không nhân
    // đôi vì UUID cố định).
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

    @SubscribeEvent
    public static void onDimension(
            PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            refresh(p);
    }

    @SubscribeEvent
    public static void onLogout(
            PlayerEvent.PlayerLoggedOutEvent e) {
        PENDING.remove(e.getEntity().getUUID());
    }

    // ----- Last Stand: giảm sát thương nhận
    // khi máu thấp -----
    @SubscribeEvent(
            priority = EventPriority.LOW)
    public static void onHurt(
            LivingHurtEvent e) {

        if (e.getEntity().level()
                .isClientSide())
            return;

        if (isDirectAttack(e.getSource())
                &&
                e.getSource().getDirectEntity()
                        instanceof ServerPlayer attacker) {

            applyOffense(attacker, e);
        }

        if (e.getEntity() instanceof ServerPlayer target) {
            applyDefense(target, e);
        }
    }

    // ----- Harvest: hồi máu khi hạ quái -----
    @SubscribeEvent
    public static void onKill(
            LivingDeathEvent e) {

        if (e.getEntity() instanceof ServerPlayer dead) {
            resetCombat(dead);
        }

        if (!(e.getSource().getEntity()
                instanceof ServerPlayer p))
            return;

        if (!(e.getEntity() instanceof Mob mob))
            return;

        if (!DungeonView.isPlaying(p))
            return;

        if (!RoomTag.isRoomMob(mob))
            return;

        applyHealing(p, RuneMode.KILL);
    }
}
