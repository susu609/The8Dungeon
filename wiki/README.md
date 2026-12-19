# The8Dungeon Wiki

This directory contains the first player-facing Wiki page. It is independent of
the mod build and does not change gameplay or Gradle configuration.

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

## GitHub Pages

The existing `.github/workflows/architecture.yml` workflow builds and deploys
both the architecture reference and the game Wiki in a single Pages artifact.
It runs on relevant pushes to `main` and can be run manually under Actions.
The Wiki is published at <https://susu609.github.io/The8Dungeon/wiki/>; the
architecture reference remains at the site root.

CI regenerates `catalog.js` from the triggering commit and copies only the
four public website files into `site/wiki/`. The generated catalog is not
committed back by CI. If Rune assets are out of sync with the registry, update
the committed generated game resources before retrying the deployment.
