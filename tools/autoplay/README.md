# Auto play

A bot plays the dungeon by itself, to compare balance changes. People and AI agents use the same
Gradle tasks (Gradle panel, group `the8dungeon`, or the command line):

| Task             | What it does                                         |
|------------------|------------------------------------------------------|
| `autoPlay`       | Plays 5 runs without a window, faster than real time |
| `autoPlayReplay` | The same, and records each run as a Replay Mod file  |
| `replayViewer`   | Opens the game on the list of those recordings       |

Options: `-Pruns=20 -Pseed=1`. Run n plays seed + n - 1. In a world: `/autoplay start [runs] [seed]`
and `/autoplay stop` (operator only; it replaces the current dungeon while it runs).

## Results

`run/autoplay/<date>/`

- `runs.csv`: one row per run (WON, DIED or TIMEOUT after 10 minutes, health, killer).
- `fights.csv`: one row per room with mobs (time, damage taken and dealt).
- `history/run-*.log`: everything in order. `ACTION` is what the bot decided, `C->S` and `S->C`
  are packets with what they mean, the other lines are what the server saw. Packet totals are at
  the end, including types that get no line of their own.

Replays go to `run/replay-viewer/replay_recordings`. Fights and the death are markers on the time line.

## Limits

- The same seed gives the same rooms and mobs, but mobs still move at random: compare many runs.
- The bot uses only its sword. It does not take chests, Runes, events or the shop, and does not heal.
- Its clicks are real packets; its walking is simulated on the server.
- Natural mob spawning is off while it plays.
- What a bot starts with is `autoplay/BotProfile`.
