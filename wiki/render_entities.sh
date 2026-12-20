#!/bin/sh
# Headless Wiki sprites. Only the isolated, generated build directory is reset.
set -eu
RUN=build/wiki-entity-render/run
rm -rf "$RUN"
mkdir -p "$RUN"
cat > "$RUN/options.txt" <<'OPT'
onboardAccessibility:false
lang:en_us
narrator:0
soundCategory_master:0.0
tutorialStep:none
pauseOnLostFocus:false
renderDistance:3
simulationDistance:5
graphicsMode:1
maxFps:30
enableVsync:false
OPT
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
timeout --kill-after=30s 12m xvfb-run -a -s "-screen 0 1280x720x24" \
    sh ./gradlew runWikiClient --console=plain --no-configuration-cache
python3 wiki/validate_entity_icons.py "$RUN/wiki-export"
