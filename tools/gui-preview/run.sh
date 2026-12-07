#!/bin/sh
# Headless GUI screenshots (Xvfb + Mesa llvmpipe).
# Usage from repo root: sh tools/gui-preview/run.sh [lang]
# Output: build/gui-preview/shots/<screen>-gui<scale>.png
set -e
LANG_CODE=${1:-en_us}
RUN=build/gui-preview/run
mkdir -p "$RUN" build/gui-preview/shots
# Skip first-launch prompts; fixed language.
cat > "$RUN/options.txt" <<OPT
onboardAccessibility:false
lang:$LANG_CODE
narrator:0
soundCategory_master:0.0
tutorialStep:none
OPT
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
exec xvfb-run -a -s "-screen 0 1920x1080x24" \
    sh ./gradlew runGuiPreview -PguiPreview --console=plain
