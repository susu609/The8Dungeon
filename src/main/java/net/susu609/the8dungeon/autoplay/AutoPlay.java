package net.susu609.the8dungeon.autoplay;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Role;
import net.susu609.the8dungeon.dungeon.DungeonLayout.Room;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * One auto play session: the same bot plays the dungeon of seed, seed + 1, ... one after another.
 * People online watch meanwhile. The old dungeon is built again, unexplored, at the end.
 */
public final class AutoPlay {
    /** A run this long is stuck: 10 minutes. */
    private static final int MAX_RUN_TICKS = 12000;
    /** The client must know the bot before it can take its camera. */
    private static final int CAMERA_TICK = 20;
    private static final DateTimeFormatter FOLDER_NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private static @Nullable AutoPlay session;
    private static Map<RunReport.Outcome, Integer> last = Map.of();

    private final MinecraftServer server;
    private final ServerLevel level;
    private final BotProfile profile;
    private final int runs;
    private final long firstSeed;
    private final long oldSeed;
    private final int oldFloor;
    private final boolean oldSpawning;
    private final long oldDayTime;
    private final Path folder;
    private final Map<UUID, GameType> watchers = new HashMap<>();
    private final Map<RunReport.Outcome, Integer> outcomes = new EnumMap<>(RunReport.Outcome.class);

    private int run;
    private int ticks;
    private int lastRoom;
    private boolean dead;
    private RunReport report;
    private @Nullable BotPlayer bot;

    private AutoPlay(MinecraftServer server, BotProfile profile, int runs, long firstSeed) {
        this.server = server;
        this.level = server.overworld();
        this.profile = profile;
        this.runs = runs;
        this.firstSeed = firstSeed;
        DungeonSavedData data = DungeonSavedData.get(level);
        this.oldSeed = data.present() ? data.seed() : level.getSeed();
        this.oldFloor = data.floor();
        this.oldDayTime = level.getDayTime();
        // A stray monster of the night would blur the numbers of the room it walks into.
        this.oldSpawning = level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        String out = System.getProperty("susu609.autoplay.out");
        Path root = out != null ? Path.of(out) : server.getServerDirectory().toPath().resolve("autoplay");
        this.folder = root.resolve(LocalDateTime.now().format(FOLDER_NAME)).toAbsolutePath().normalize();
        RunReport.startFiles(folder);
    }

    // ---------- Session ----------

    public static boolean isRunning() {
        return session != null;
    }

    /** False when a session is already going on. */
    public static boolean start(MinecraftServer server, BotProfile profile, int runs, long firstSeed) {
        if (session != null) return false;
        session = new AutoPlay(server, profile, runs, firstSeed);
        return true;
    }

    /** Stops now and gives the dungeon back; false when nothing was running. */
    public static boolean stop() {
        if (session == null) return false;
        session.finish();
        return true;
    }

    /** The world is closing: only the bot has to go. */
    static void abandon() {
        if (session == null) return;
        session.removeBot("Seed " + session.seed() + ": stopped");
        session.restoreLevel();
        session = null;
    }

    private void restoreLevel() {
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(oldSpawning, server);
        level.setDayTime(oldDayTime);
    }

    private void removeBot(String replayTitle) {
        if (bot == null) return;
        if (bot.recorder() != null) bot.recorder().close(replayTitle);
        BotPlayer leaving = bot;
        bot = null;   // first, so packets about leaving are no longer noted
        leaving.leave();
    }

    /** How the runs of the last finished session ended. */
    public static Map<RunReport.Outcome, Integer> lastOutcomes() {
        return last;
    }

    static void tick() {
        if (session == null) return;
        if (session.bot == null) session.startRun();
        else session.tickRun();
    }

    private void finish() {
        removeBot("Seed " + seed() + ": stopped");
        restoreLevel();
        session = null;
        last = Map.copyOf(outcomes);
        build(oldSeed, oldFloor);
        releaseWatchers();
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.susu609.autoplay.done",
                outcomes.values().stream().mapToInt(Integer::intValue).sum(),
                outcomes.getOrDefault(RunReport.Outcome.WON, 0),
                outcomes.getOrDefault(RunReport.Outcome.DIED, 0),
                outcomes.getOrDefault(RunReport.Outcome.TIMEOUT, 0),
                folder.toString()), false);
    }

    // ---------- One run ----------

    private void startRun() {
        DungeonLayout layout = build(seed(), 1);
        Vec3 start = DungeonService.startPos(layout);
        ticks = 0;
        dead = false;
        lastRoom = -1;
        report = new RunReport();
        if (replayFile() != null)
            waitForLight(layout);
        bot = BotPlayer.join(server, profile, start, replayFile());
        holdWatchers(start);
        note("START", "seed " + seed() + ", bot " + profile.id() + ", " + layout.rooms().size() + " rooms");
    }

    /**
     * Chunks are recorded as they are when
     * the bot joins: without this, the
     * torches light nothing.
     */
    private void waitForLight(
            DungeonLayout layout) {
        ThreadedLevelLightEngine light =
                level.getChunkSource()
                        .getLightEngine();
        BlockPos origin =
                DungeonBuilder.fixedOrigin(
                        layout.params());
        List<CompletableFuture<?>> lit =
                new ArrayList<>();
        for (int x = 0;
             x < layout.params().gridW(); x++)
            for (int z = 0;
                 z < layout.params().gridD();
                 z++)
                lit.add(light.lightChunk(
                        level.getChunkAt(
                                origin.offset(
                                        x * 16,
                                        0, z *
                                                16)),
                        true));
        server.managedBlock(() -> {
            light.tryScheduleUpdate();   //
            // the server does this once per
            // tick, but it is waiting here
            return lit.stream().allMatch(
                    CompletableFuture::isDone);
        });
    }

    private long seed() {
        return firstSeed + run;
    }

    /** Recording is off unless a folder is given, as the autoPlayReplay task does. */
    private @Nullable Path replayFile() {
        String replays = System.getProperty("susu609.autoplay.replays");
        return replays == null ? null : Path.of(replays, String.format(Locale.ROOT, "%s_run-%03d_seed-%d.mcpr",
                folder.getFileName(), run + 1, seed()));
    }

    private static void mark(String name) {
        BotRecorder recorder = session.bot.recorder();
        if (recorder != null) recorder.mark(name);
    }

    private void tickRun() {
        ticks++;
        if (ticks == CAMERA_TICK) watchers().forEach(p -> p.setCamera(bot));
        DungeonView view = DungeonView.of(level);
        if (view == null) return;
        if (!dead) trackFight(view);
        if (dead) endRun(view, RunReport.Outcome.DIED);
        else if (isBossCleared(view)) endRun(view, RunReport.Outcome.WON);
        else if (ticks >= MAX_RUN_TICKS) endRun(view, RunReport.Outcome.TIMEOUT);
    }

    private void trackFight(DungeonView view) {
        Room room = view.roomAtChunk(bot.getBlockX() >> 4, bot.getBlockZ() >> 4);
        if (room == null) return;
        if (room.id() != lastRoom) note("ENTER", "distance " + view.layout().distanceFromStart(room));
        lastRoom = room.id();
        boolean combat = view.data().state(room.id()) == RoomState.COMBAT;
        if (combat && !report.isFighting(room.id())) {
            String tag = RoomTag.of(room);
            List<Mob> mobs = level.getEntitiesOfClass(Mob.class, DungeonBuilder.roomBox(view.origin(), room),
                    m -> m.getTags().contains(tag));
            RunReport.Fight fight = new RunReport.Fight(room.id(), view.layout().roleOf(room).name(),
                    view.layout().distanceFromStart(room), mobs, ticks, bot.getHealth());
            report.begin(fight);
            note("FIGHT", fight.mobs);
            mark("Room " + room.id() + ": " + fight.mobs);
        } else if (!combat && report.isFighting(room.id())) {
            note("CLEARED", "");
            report.end(true, ticks, bot.getHealth());
        }
    }

    private static boolean isBossCleared(DungeonView view) {
        return view.layout().rooms().stream().anyMatch(r -> view.layout().roleOf(r) == Role.BOSS
                && view.data().state(r.id()) == RoomState.CLEARED);
    }

    private void endRun(DungeonView view, RunReport.Outcome outcome) {
        float health = dead ? 0F : bot.getHealth();
        note("END", outcome.name());
        report.end(false, ticks, health);   // no effect after a cleared fight
        int rooms = (int) view.layout().rooms().stream()
                .filter(r -> view.data().state(r.id()) == RoomState.CLEARED).count();
        report.addPacketTotals(bot.packets().totals());
        report.save(folder, run + 1, profile.id(), seed(), outcome, ticks, rooms, health);
        outcomes.merge(outcome, 1, Integer::sum);
        removeBot("Seed " + seed() + ": " + outcome);
        if (++run >= runs) finish();
    }

    private DungeonLayout build(long seed, int floor) {
        DungeonLayout layout = DungeonService.build(level, seed, floor);
        clearLeftovers(layout);
        server.getPlayerList().getPlayers().forEach(DungeonSync::sendSnapshot);
        return layout;
    }

    /** Drops, arrows and stray monsters would help or hurt the next run. */
    private void clearLeftovers(DungeonLayout layout) {
        var origin = DungeonBuilder.fixedOrigin(layout.params());
        AABB area = new AABB(origin, origin.offset(layout.params().gridW() * 16,
                DungeonBuilder.totalHeight(), layout.params().gridD() * 16));
        level.getEntitiesOfClass(Entity.class, area, e -> e instanceof ItemEntity
                || e instanceof ExperienceOrb || e instanceof Projectile
                || e instanceof Enemy && !RoomTag.isRoomMob(e)).forEach(Entity::discard);
    }

    // ---------- Watchers ----------

    /** A person in survival would fight along and keep the run alive, so everyone watches. */
    private void holdWatchers(Vec3 start) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player == bot) continue;
            watchers.putIfAbsent(player.getUUID(), player.gameMode.getGameModeForPlayer());
            player.setGameMode(GameType.SPECTATOR);
            player.setCamera(player);
            player.teleportTo(level, start.x, start.y, start.z, player.getYRot(), player.getXRot());
        }
    }

    private List<ServerPlayer> watchers() {
        return watchers.keySet().stream().map(server.getPlayerList()::getPlayer)
                .filter(p -> p != null && p.isSpectator()).toList();
    }

    private void releaseWatchers() {
        DungeonView view = DungeonView.of(level);
        if (view == null) return;
        Vec3 start = DungeonService.startPos(view.layout());
        for (ServerPlayer player : watchers()) {
            player.setCamera(player);
            player.teleportTo(level, start.x, start.y, start.z, player.getYRot(), 0F);
            player.setGameMode(watchers.get(player.getUUID()));
        }
    }

    // ---------- Measures, called by AutoPlayHandler ----------

    static boolean isBot(Entity entity) {
        return session != null && entity == session.bot;
    }

    static void onBotDeath(DamageSource source) {
        session.dead = true;
        session.report.killer = nameOf(source).replaceAll("#.*", "");
        note("DEATH", "killed by " + nameOf(source));
        mark("Killed by " + session.report.killer);
        session.bot.setHealth(1F);
        session.bot.setInvulnerable(true);   // until the end of this tick, when the bot leaves
    }

    static void onMobDeath(Entity mob) {
        if (session != null && RoomTag.isRoomMob(mob)) note("KILL", nameOf(mob));
    }

    static void onDamage(LivingEntity victim, DamageSource source, float amount) {
        if (session == null || session.report == null) return;
        String detail = String.format(Locale.ROOT, "%.1f, ", amount);
        if (isBot(victim)) {
            session.report.addTaken(amount);
            note("HURT", detail + "by " + nameOf(source));
        } else if (RoomTag.isRoomMob(victim)) {
            session.report.addDealt(amount);
            note("DAMAGE", detail + "to " + nameOf(victim) + String.format(Locale.ROOT, ", %.1f left, by %s",
                    victim.getHealth() - amount, nameOf(source)));
        }
    }

    /** Adds a line to the history of the current run. */
    static void note(String event, String detail) {
        if (session == null || session.bot == null) return;
        DungeonView view = DungeonView.of(session.level);
        Room room = view == null ? null
                : view.roomAtChunk(session.bot.getBlockX() >> 4, session.bot.getBlockZ() >> 4);
        String where = room == null ? "-" : room.id() + " " + view.layout().roleOf(room);
        session.report.note(session.ticks, session.dead ? 0F : session.bot.getHealth(), where, event, detail);
    }

    private static String nameOf(DamageSource source) {
        return source.getEntity() == null ? source.getMsgId() : nameOf(source.getEntity());
    }

    /** The id tells two mobs of the same type apart. */
    static String nameOf(Entity entity) {
        String type = EntityType.getKey(entity.getType()).getPath();
        return entity instanceof ServerPlayer ? "bot" : type + "#" + entity.getId();
    }
}
