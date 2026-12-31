package net.susu609.the8dungeon.autoplay;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.susu609.the8dungeon.Susu609Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * What one run leaves behind, in the folder of its session: a row in runs.csv, a row per fight in
 * fights.csv, and history/run-*.log with every action and event in order.
 */
public final class RunReport {
    public enum Outcome {WON, DIED, TIMEOUT}

    private static final String RUN_HEADER =
            "run,profile,seed,outcome,seconds,rooms_cleared,health_left,damage_taken,damage_dealt,killer";
    private static final String FIGHT_HEADER =
            "run,profile,seed,room,role,distance,mobs,result,seconds,health_before,health_after,"
                    + "damage_taken,hits_taken,damage_dealt";

    /** One fight; changes while it runs. */
    static final class Fight {
        final int room;
        final String role;
        final int distance;
        final String mobs;
        final int startTick;
        final float healthBefore;
        float taken;
        int hits;
        float dealt;
        int endTick;
        float healthAfter;
        String result = "lost";

        Fight(int room, String role, int distance, List<Mob> mobs, int startTick, float healthBefore) {
            this.room = room;
            this.role = role;
            this.distance = distance;
            this.mobs = mobs.stream().map(m -> EntityType.getKey(m.getType()).getPath()).sorted()
                    .collect(Collectors.joining(" "));
            this.startTick = startTick;
            this.healthBefore = healthBefore;
        }

        private String row() {
            return String.format(Locale.ROOT, "%d,%s,%d,%s,%s,%.1f,%.1f,%.1f,%.1f,%d,%.1f",
                    room, role, distance, mobs, result, (endTick - startTick) / 20.0,
                    healthBefore, healthAfter, taken, hits, dealt);
        }
    }

    final List<Fight> fights = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    String killer = "";
    private Fight current;

    void begin(Fight fight) {
        fights.add(fight);
        current = fight;
    }

    boolean isFighting(int room) {
        return current != null && current.room == room;
    }

    /** Ends the fight that is going on, if there is one. */
    void end(boolean cleared, int tick, float health) {
        if (current == null) return;
        current.result = cleared ? "cleared" : "lost";
        current.endTick = tick;
        current.healthAfter = health;
        current = null;
    }

    void addTaken(float amount) {
        if (current == null) return;
        current.taken += amount;
        current.hits++;
    }

    void addDealt(float amount) {
        if (current != null) current.dealt += amount;
    }

    /** One line: time, health, room, event, detail. */
    void note(int tick, float health, String room, String event, String detail) {
        history.add(String.format(Locale.ROOT, "%02d:%05.2f | HP %4.1f | %-12s | %-8s | %s",
                tick / 1200, tick % 1200 / 20.0, health, room, event, detail));
    }

    void addPacketTotals(List<String> totals) {
        history.add("");
        history.add("Packets of this run:");
        history.addAll(totals);
    }

    /** Creates the files with their header. */
    static void startFiles(Path folder) {
        write(folder.resolve("runs.csv"), List.of(RUN_HEADER));
        write(folder.resolve("fights.csv"), List.of(FIGHT_HEADER));
    }

    void save(Path folder, int run, String profile, long seed, Outcome outcome, int ticks, int rooms, float health) {
        String key = run + "," + profile + "," + seed + ",";
        double taken = fights.stream().mapToDouble(f -> f.taken).sum();
        double dealt = fights.stream().mapToDouble(f -> f.dealt).sum();
        write(folder.resolve("runs.csv"), List.of(key + String.format(Locale.ROOT, "%s,%.1f,%d,%.1f,%.1f,%.1f,%s",
                outcome, ticks / 20.0, rooms, health, taken, dealt, killer)));
        write(folder.resolve("fights.csv"), fights.stream().map(f -> key + f.row()).toList());
        write(folder.resolve("history").resolve(String.format(Locale.ROOT, "run-%03d_seed-%d.log", run, seed)),
                history);
    }

    // A measuring tool must not stop the server when the disk refuses a line.
    private static void write(Path file, List<String> lines) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Susu609Mod.LOGGER.error("Could not write auto play file {}", file, e);
        }
    }
}
