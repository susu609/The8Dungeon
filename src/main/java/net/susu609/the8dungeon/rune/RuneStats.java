package net.susu609.the8dungeon.rune;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Runes that change attributes: BOOST on STR
 * ..LCK, and mana/stamina regeneration.
 * <p>
 * StatWithoutRune = the attribute as vanilla
 * computes it, WITHOUT any rune modifier
 * (traits stay). Bonus = flat + round
 * (StatWithoutRune x percent), floor with
 * roundDown.
 * Each rune is one ADDITION modifier with
 * the fixed UUID "susu609:rune/&lt;id&gt;".
 * Several runes on one stat all start from
 * the same StatWithoutRune (no compounding).
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID)
public final class RuneStats {
    private static final String PREFIX =
            Susu609Mod.MODID + ":rune/";

    /**
     * Players with a refresh queued: many
     * stat changes in one tick become one
     * refresh.
     */
    private static final Set<UUID> PENDING =
            new HashSet<>();

    /**
     * Set while refreshing, so our own
     * changes do not trigger another refresh.
     */
    private static boolean refreshing;

    private RuneStats() {
    }

    // Transient modifiers are lost on login
    // and respawn. Installing them again never
    // doubles them, because the UUIDs are
    // fixed.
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

    /**
     * Called by ModAttributeMap when STR.
     * .LCK change (traits, debug...). Cannot
     * loop:
     * the bonus depends only on
     * StatWithoutRune, so a second refresh
     * changes nothing.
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

    /**
     * Reinstalls every rune modifier of the
     * player, then updates HP, mana and
     * stamina.
     */
    public static void refresh(ServerPlayer p) {
        PENDING.remove(p.getUUID());
        if (p.level().isClientSide() ||
                p.isRemoved()) return;
        boolean changed = false;
        refreshing = true;
        try {
            for (Map.Entry<Attribute,
                    List<RuneDefinition>> e :
                    boostsByStat(
                    p).entrySet()) {
                AttributeInstance inst =
                        p.getAttribute(
                                e.getKey());
                if (inst != null) changed |=
                        syncAttribute(inst,
                                e.getValue());
            }
            syncRegen(p,
                    ModAttributesRegistry.STAMINA_REGEN.get(),
                    RuneEffectType.STAMINA_REGEN);
            syncRegen(p,
                    ModAttributesRegistry.MANA_REGEN.get(),
                    RuneEffectType.MANA_REGEN);
        } finally {
            refreshing = false;
        }
        if (changed)
            DerivedStatHandler.updateDerivedStats(
                    p);
    }

    /**
     * Every stat is a key, also without
     * runes, so that old modifiers get removed.
     */
    private static Map<Attribute,
            List<RuneDefinition>> boostsByStat(
            ServerPlayer p) {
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
        return byStat;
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
            case LCK ->
                    ModAttributesRegistry.LCK.get();
            default -> null;
        };
    }

    /**
     * Makes the rune modifiers of one
     * attribute match the wanted runes.
     * Touches only
     * modifiers named "susu609:rune/...",
     * and only where the amount differs.
     *
     * @return true if anything changed
     */
    public static boolean syncAttribute(
            AttributeInstance inst,
            List<RuneDefinition> wanted) {
        Map<UUID, RuneDefinition> want =
                new LinkedHashMap<>();
        for (RuneDefinition d : wanted)
            want.put(modifierId(d.id()), d);
        boolean changed = removeUnwanted(inst,
                want.keySet());

        double without = statWithoutRune(inst);
        double factor = additionFactor(inst);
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

    private static boolean removeUnwanted(
            AttributeInstance inst,
            Set<UUID> wanted) {
        boolean changed = false;
        for (Operation op : Operation.values())
            for (AttributeModifier m :
                    List.copyOf(
                    inst.getModifiers(op)))
                if (isRuneModifier(m) && (op !=
                        Operation.ADDITION ||
                        !wanted.contains(
                                m.getId()))) {
                    inst.removeModifier(
                            m.getId());
                    changed = true;
                }
        return changed;
    }

    private static void syncRegen(
            ServerPlayer p, Attribute attribute,
            RuneEffectType effect) {
        AttributeInstance inst =
                p.getAttribute(attribute);
        if (inst == null) return;
        double amount =
                RuneEffects.passiveMultiplier(p,
                        effect, false) - 1.0D;
        String id = "resource/" + effect.name();
        UUID uuid = modifierId(id);
        AttributeModifier current =
                inst.getModifier(uuid);
        if (current != null &&
                current.getAmount() == amount
                && current.getOperation() ==
                Operation.MULTIPLY_TOTAL)
            return;
        if (current != null)
            inst.removeModifier(uuid);
        if (amount != 0.0D)
            inst.addTransientModifier(
                    new AttributeModifier(
                            uuid, PREFIX + id,
                            amount,
                            Operation.MULTIPLY_TOTAL));
    }

    // ---- formulas ----

    public static UUID modifierId(
            String runeId) {
        return UUID.nameUUIDFromBytes(
                (PREFIX + runeId).getBytes(
                        StandardCharsets.UTF_8));
    }

    private static boolean isRuneModifier(
            AttributeModifier m) {
        return m.getName().startsWith(PREFIX);
    }

    /**
     * AttributeInstance.calculateValue()
     * without the rune modifiers.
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
     * How much the MULTIPLY_* modifiers
     * scale an ADDITION. Dividing by it gives
     * FinalStat = StatWithoutRune + Bonus.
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

    /**
     * No rune uses roundDown = false yet; it
     * rounds to the nearest.
     */
    public static double bonus(RuneDefinition d,
                               double statWithoutRune) {
        double raw = statWithoutRune *
                d.param("percent");
        return d.param("flat") +
                (d.roundDown() ?
                        Math.floor(raw) :
                        Math.round(raw));
    }
}
