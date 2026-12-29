# The8Dungeon Wiki

This directory contains the player-facing Wiki. The static catalog can be
built independently of the client. Actual entity renders require the isolated
Forge development client, without changing normal gameplay.

## Preview

Open `wiki/index.html` in a browser, or serve the repository locally:

```sh
python3 -m http.server 8000
```

Visit `http://localhost:8000/wiki/`. No external frontend dependencies are needed.

## Update the game catalog

After updating game data, run the existing game datagen task if Rune assets or
localization changed, then run:

```sh
python3 wiki/build_catalog.py
```

The extractor reads selected Java registry/enum declarations, English
localization, and generated Rune item models and textures. The generated
`catalog.js` contains the catalog, the game logo and the referenced texture
layers, with their source commit SHA. The page uses those entries for navigation,
counts, search, filtering and source links.

The extractor targets the current Java declaration conventions; changes to
those conventions may require updating it. The catalog is an initial overview,
not an exhaustive reference for all Minecraft items, entities or gameplay
mechanics. Run the generator from a committed source revision so its source
links match the revision being documented.

## Capture isometric entity icons

The development client can export transparent 512 × 512 PNGs using the actual
registered entity renderers. The orthographic front-right view uses yaw 45°
and pitch 35.26439°. A neutral lightmap and camera-space key/fill lights
keep the sprites independent of the preview world's ambient light. The lightmap
is restored after capture. Actual alpha bounds are measured before a second
native-resolution render, so the longest edge fills roughly 84% of the square
and Small Spider remains at half scale. Pixel RGB is not brightness-filtered.
The export includes every `RoomMob` variant and the
Jammed Chest event. Separate archer/melee equipment and the room slime size
are reflected. Unknown Elixir and Ancient Shrine are left as fallback symbols
until a representative event-specific block state is selected.

1. Launch the development client (`./gradlew runClient`) and enter a world.
2. Use Fast or Fancy graphics, keep the HUD visible, and run
   `/wiki_export_entities` in chat. The command is development-only, local to
   the client, and does not spawn preview entities in the world.
3. Inspect the PNGs in the client game directory under
   `wiki-export/entity-icons/` (normally `run/wiki-export/entity-icons/`).
   Check that the front faces right, equipment is correct, and edges are
   transparent and unclipped. If the command failed, do not publish partial
   output; check `latest.log`.
4. Copy the reviewed PNGs into `wiki/entity-icons/` and commit them. Run
   `python3 wiki/build_catalog.py` to preview the updated Wiki locally.

The catalog associates images with the existing entry IDs. Optional local
images keep the regular text/symbol fallback when absent. CI instead requires
all RoomMob and Jammed Chest images and uses actual exported PNGs.

For headless generation on Linux, install Xvfb, Xauth, Mesa software OpenGL,
OpenAL and Python Pillow, then run `sh wiki/render_entities.sh` from the repo
root. It creates a fresh game directory at `build/wiki-entity-render/run/`,
opens a disposable world, captures textures with the real renderers, and
stops the client. It validates the completion marker, exact expected ID set,
RGBA dimensions, transparent margins, measured silhouette coverage and center,
and distinct Skeleton and Spider variants. No
normal game save or development-client configuration is touched.

## GitHub Pages

The existing `.github/workflows/architecture.yml` workflow builds and deploys
both the architecture reference and the game Wiki in a single Pages artifact.
It runs **automatically on every push to main** that touches the game source,
resources, build files or `wiki/`, so the published Wiki follows the repository
without running `build_catalog.py` by hand. It can also be started manually
under Actions (choose the main branch, then Run workflow). Only a manual run
commits the refreshed `docs/ARCHITECTURE.md`; automatic runs never commit to
main. Before deployment it runs the isolated headless client and validates the
full image set. If rendering fails, deployment stops and the
previous published site remains available. Download the image or diagnostics
artifact on the workflow run page.
The Wiki is published at <https://susu609.github.io/The8Dungeon/wiki/>; the
architecture reference remains at the site root.

CI regenerates `catalog.js` using the triggering commit and the freshly rendered
sprites (embedded as PNG data), then copies only the
four public website files into `site/wiki/`. The generated catalog is not
committed back by CI. If Rune assets are out of sync with the registry, update
the committed generated game resources before retrying the deployment.
