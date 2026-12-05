#!/bin/sh
# Compiles RoomObstacles (pure Java) with its few dependencies and runs ObstacleCheck.
set -e
S=src/main/java/net/susu609/the8dungeon
OUT=$(mktemp -d)
javac -d "$OUT" $S/dungeon/RoomObstacles.java $S/dungeon/DungeonLayout.java $S/dungeon/RoomPreset.java \
  $S/dungeon/DungeonParams.java $S/world/WorldRandom.java tools/room-obstacles/ObstacleCheck.java
java -cp "$OUT" net.susu609.the8dungeon.dungeon.ObstacleCheck
