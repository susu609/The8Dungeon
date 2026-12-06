#!/bin/sh
# Compiles DynamicLightMath (pure Java) and runs DynamicLightCheck.
set -e
OUT=$(mktemp -d)
javac -d "$OUT" src/main/java/net/susu609/the8dungeon/client/light/DynamicLightMath.java \
  tools/dynamic-light/DynamicLightCheck.java
java -cp "$OUT" net.susu609.the8dungeon.client.light.DynamicLightCheck
