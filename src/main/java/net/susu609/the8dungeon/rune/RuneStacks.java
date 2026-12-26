package net.susu609.the8dungeon.rune;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.dungeon.RoomTag;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Stacks of STACKING runes. They belong to
 * one fight: leaving the room, its end or
 * death clears them.
 */
public final class RuneStacks {
    private static final Map<ServerPlayer,
            Integer>
            COMBAT_ROOMS = new WeakHashMap<>();
    private static final Map<ServerPlayer,
            Map<String, Integer>>
            COMBAT_STACKS = new WeakHashMap<>();

    private RuneStacks() {
    }

    public static int getStacks(ServerPlayer p,
                                String runeId) {
        if (!validateCombat(p)) return 0;
        Map<String, Integer> stacks =
                COMBAT_STACKS.get(p);
        return stacks == null ? 0 :
                stacks.getOrDefault(runeId, 0);
    }

    /**
     * A charged melee hit landed
     * (CombatEvent): one stack for each
     * per-combat rune.
     */
    public static void onValidHit(
            ServerPlayer p,
            LivingEntity target) {
        if (!validateCombat(p) ||
                !isCombatHit(p, target)) return;
        for (RuneDefinition d :
                PlayerRunes.owned(
                p)) {
            if (d.effect() ==
                    RuneEffectType.DAMAGE &&
                    d.mode() ==
                            RuneMode.STACKING
                    && d.param("per_combat") ==
                    1.0) addStack(p, d);
        }
    }

    private static void addStack(ServerPlayer p,
                                 RuneDefinition d) {
        int max = d.params()
                .getOrDefault("max", 1.0)
                .intValue();
        COMBAT_STACKS.computeIfAbsent(p,
                        key -> new HashMap<>())
                .compute(d.id(),
                        (id, old) -> Math.min(
                                max,
                                old == null ?
                                        1 :
                                        old +
                                                1));
    }

    public static void resetCombat(
            ServerPlayer p) {
        COMBAT_STACKS.remove(p);
        COMBAT_ROOMS.remove(p);
    }

    public static void resetRune(ServerPlayer p,
                                 String runeId) {
        Map<String, Integer> stacks =
                COMBAT_STACKS.get(p);
        if (stacks != null)
            stacks.remove(runeId);
    }

    /**
     * Player and target are in the same
     * fight: the player's room, in COMBAT,
     * owns the target.
     */
    public static boolean isCombatHit(
            ServerPlayer p,
            LivingEntity target) {
        if (p.level() != target.level())
            return false;
        DungeonLayout.Room room = combatRoom(p);
        if (room == null) return false;
        Integer targetRoom =
                RoomTag.roomIdOf(target);
        return targetRoom != null &&
                targetRoom == room.id();
    }

    /**
     * Clears stacks from another fight.
     * False: the player is not in a fight now.
     */
    private static boolean validateCombat(
            ServerPlayer p) {
        DungeonLayout.Room room = combatRoom(p);
        if (room == null) {
            resetCombat(p);
            return false;
        }
        Integer previous = COMBAT_ROOMS.get(p);
        if (previous == null ||
                previous != room.id()) {
            resetCombat(p);
            COMBAT_ROOMS.put(p, room.id());
        }
        return true;
    }

    /**
     * The room in COMBAT the player stands
     * in, else null.
     */
    private static @Nullable DungeonLayout.Room combatRoom(
            ServerPlayer p) {
        if (!DungeonView.isPlaying(p))
            return null;
        DungeonView view =
                DungeonView.of(p.serverLevel());
        if (view == null) return null;
        DungeonLayout.Room room =
                view.roomAtChunk(
                        p.chunkPosition().x,
                        p.chunkPosition().z);
        return room != null &&
                view.data().state(room.id()) ==
                        RoomState.COMBAT ?
                room : null;
    }
}
