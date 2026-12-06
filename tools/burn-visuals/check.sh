#!/bin/sh
# Compiles BurnVisuals (pure Java) and runs BurnVisualsCheck.
set -e
OUT=$(mktemp -d)
javac -d "$OUT" src/main/java/net/susu609/the8dungeon/client/particle/BurnVisuals.java \
  tools/burn-visuals/BurnVisualsCheck.java
java -cp "$OUT" net.susu609.the8dungeon.client.particle.BurnVisualsCheck
