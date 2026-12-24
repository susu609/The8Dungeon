import net.susu609.the8dungeon.dungeon.*;
import net.susu609.the8dungeon.world.WorldRandom;

public class GatePolicyTest {
    public static void main(String[] args) {
        int checks = 0;
        for (RoomState from : RoomState.values()) {
            for (RoomState to : RoomState.values()) {
                boolean expected = from == RoomState.CLEARED && to == RoomState.COMBAT;
                if (from.allowsReinforcementTo(to) != expected) throw new AssertionError(from + " -> " + to);
                checks++;
            }
        }
        int doors = 0;
        for (int seed = 0; seed < 10000; seed++) {
            var layout = DungeonLayout.generate(new WorldRandom(seed), DungeonParams.current());
            for (var door : layout.doors()) {
                for (var room : layout.rooms()) {
                    int id = room.id();
                    int other = door.oppositeRoom(id);
                    if (id != door.a() && id != door.b()) {
                        if (other != -1) throw new AssertionError("Unrelated gate: " + seed);
                    } else if (other == id || layout.exitsOf(room).stream().noneMatch(e -> e.toRoom() == other)) {
                        throw new AssertionError("Wrong direction: " + seed);
                    }
                }
                doors++;
            }
        }
        System.out.println("PASS: " + checks + " state pairs, " + doors + " doors across 10000 seeds.");
    }
}
